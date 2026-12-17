package com.ejia.office.qa;

import android.os.Handler;
import android.os.Looper;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * 原生智能问答服务端接口层（与 H5 assets/ai/api.js 的 4 个接口保持同一契约）。
 *
 * 1. streamChat(options)        SSE 流式问答
 * 2. listSessions(callback)     历史记录列表查询
 * 3. getSessionDetail(id, cb)   指定会话详情查询
 * 4. createSession(callback)    新建会话
 *
 * 服务端未就绪时 CONFIG.useMock = true，走本地 mock 实现；
 * 联调时把 useMock 改为 false，并按需修改 BASE_URL / 路径 / 字段映射。
 */
public final class QaApi {
    private QaApi() {}

    // ===================== 1. 服务端配置（联调时主要改这里） =====================
    public static final boolean USE_MOCK = true;
    public static final String BASE_URL = "https://your-server.example.com";
    public static final String PATH_STREAM_CHAT = "/api/qa/chat/stream";
    public static final String PATH_LIST_SESSIONS = "/api/qa/sessions";
    public static final String PATH_SESSION_DETAIL = "/api/qa/sessions/{sessionId}";
    public static final String PATH_CREATE_SESSION = "/api/qa/sessions";
    public static final int CONNECT_TIMEOUT_MS = 15000;
    public static final int READ_TIMEOUT_MS = 60000;

    // ===================== 2. 数据结构 =====================
    public static class Message {
        public String role; // "user" | "assistant"
        public String content;
        public long ts;
        public List<String> suggestions = new ArrayList<>();
        public boolean streaming;
        public boolean stopped;
        public String statusLabel;

        public Message(String role, String content, long ts) {
            this.role = role;
            this.content = content;
            this.ts = ts;
        }
    }

    public static class SessionSummary {
        public String id;
        public String title;
        public long updatedAt;
        public String preview;
        public int turns;
    }

    public static class SessionDetail {
        public String id;
        public String title;
        public long createdAt;
        public long updatedAt;
        public List<Message> messages = new ArrayList<>();
    }

    public interface Callback<T> {
        void onSuccess(T value);
        void onError(Exception error);
    }

    public interface StreamCallbacks {
        void onStatus(String label);
        void onDelta(String piece);
        void onDone(String content, List<String> suggestions);
        void onError(Exception error);
    }

    public interface StreamHandle {
        void abort();
    }

    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final ExecutorService IO = Executors.newCachedThreadPool();

    private static <T> void postSuccess(Callback<T> callback, T value) {
        MAIN.post(() -> {
            if (callback != null) callback.onSuccess(value);
        });
    }

    private static void postError(Callback<?> callback, Exception error) {
        MAIN.post(() -> {
            if (callback != null) callback.onError(error);
        });
    }

    // ===================== 3. 对外出口（mock / 真实实现按配置切换） =====================

    public static void createSession(Callback<SessionDetail> callback) {
        if (USE_MOCK) {
            postSuccess(callback, mockCreateSession());
            return;
        }
        IO.execute(() -> {
            try {
                postSuccess(callback, realCreateSession());
            } catch (Exception error) {
                postError(callback, error);
            }
        });
    }

    public static void listSessions(Callback<List<SessionSummary>> callback) {
        if (USE_MOCK) {
            postSuccess(callback, mockListSessions());
            return;
        }
        IO.execute(() -> {
            try {
                postSuccess(callback, realListSessions());
            } catch (Exception error) {
                postError(callback, error);
            }
        });
    }

    public static void getSessionDetail(String sessionId, Callback<SessionDetail> callback) {
        if (USE_MOCK) {
            try {
                postSuccess(callback, mockGetSessionDetail(sessionId));
            } catch (Exception error) {
                postError(callback, error);
            }
            return;
        }
        IO.execute(() -> {
            try {
                postSuccess(callback, realGetSessionDetail(sessionId));
            } catch (Exception error) {
                postError(callback, error);
            }
        });
    }

    public static StreamHandle streamChat(String sessionId, String prompt, StreamCallbacks callbacks) {
        if (USE_MOCK) {
            return mockStreamChat(sessionId, prompt, callbacks);
        }
        return realStreamChat(sessionId, prompt, callbacks);
    }

    // ===================== 4. 真实接口实现 =====================

    private static HttpURLConnection open(String method, String path, String body, String... pathParams) throws IOException {
        String url = BASE_URL + path;
        for (int i = 0; i + 1 < pathParams.length; i += 2) {
            url = url.replace("{" + pathParams[i] + "}", pathParams[i + 1]);
        }
        HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
        conn.setRequestMethod(method);
        conn.setConnectTimeout(CONNECT_TIMEOUT_MS);
        conn.setReadTimeout(READ_TIMEOUT_MS);
        conn.setRequestProperty("Content-Type", "application/json; charset=utf-8");
        conn.setRequestProperty("Accept", method.equals("POST") ? "text/event-stream, application/json" : "application/json");
        // 如服务端需要登录态，在这里统一补充，例如：
        // conn.setRequestProperty("Authorization", "Bearer " + token);
        if (body != null) {
            conn.setDoOutput(true);
            byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
            try (OutputStream out = conn.getOutputStream()) {
                out.write(bytes);
            }
        }
        int code = conn.getResponseCode();
        if (code < 200 || code >= 300) {
            conn.disconnect();
            throw new IOException("HTTP " + code);
        }
        return conn;
    }

    private static String readAll(InputStream in) throws IOException {
        StringBuilder sb = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            char[] buf = new char[4096];
            int n;
            while ((n = reader.read(buf)) != -1) sb.append(buf, 0, n);
        }
        return sb.toString();
    }

    private static JSONObject unwrapData(JSONObject payload) {
        if (payload != null && payload.has("data") && !payload.isNull("data")) {
            JSONObject data = payload.optJSONObject("data");
            if (data != null) return data;
        }
        return payload;
    }

    private static SessionDetail realCreateSession() throws Exception {
        HttpURLConnection conn = open("POST", PATH_CREATE_SESSION, "{}");
        try {
            JSONObject root = new JSONObject(readAll(conn.getInputStream()));
            JSONObject data = unwrapData(root);
            SessionDetail detail = new SessionDetail();
            detail.id = data.optString("id", data.optString("sessionId", ""));
            detail.title = data.optString("title", "新会话");
            detail.createdAt = data.optLong("createdAt", System.currentTimeMillis());
            detail.updatedAt = data.optLong("updatedAt", detail.createdAt);
            return detail;
        } finally {
            conn.disconnect();
        }
    }

    private static List<SessionSummary> realListSessions() throws Exception {
        HttpURLConnection conn = open("GET", PATH_LIST_SESSIONS, null);
        try {
            JSONObject root = new JSONObject(readAll(conn.getInputStream()));
            Object data = root.has("data") ? root.opt("data") : root;
            JSONArray list = null;
            if (data instanceof JSONArray) {
                list = (JSONArray) data;
            } else if (data instanceof JSONObject) {
                JSONObject obj = (JSONObject) data;
                list = obj.optJSONArray("list");
                if (list == null) list = obj.optJSONArray("records");
            }
            List<SessionSummary> result = new ArrayList<>();
            if (list == null) return result;
            for (int i = 0; i < list.length(); i++) {
                JSONObject item = list.optJSONObject(i);
                if (item == null) continue;
                SessionSummary summary = new SessionSummary();
                summary.id = item.optString("id", item.optString("sessionId", ""));
                if (summary.id.isEmpty()) continue;
                summary.title = item.optString("title", "历史会话");
                summary.updatedAt = item.optLong("updatedAt", item.optLong("updateTime", System.currentTimeMillis()));
                String preview = item.optString("preview", "");
                if (preview.isEmpty()) {
                    String last = item.optString("lastMessage", "");
                    preview = last.isEmpty() ? "暂无对话内容" : stripMarkdown(last);
                }
                if (preview.length() > 90) preview = preview.substring(0, 90);
                summary.preview = preview;
                int turns = item.optInt("turns", 0);
                if (turns <= 0) {
                    int count = item.optInt("messageCount", 0);
                    turns = count > 0 ? (int) Math.ceil(count / 2.0) : 1;
                }
                summary.turns = Math.max(1, turns);
                result.add(summary);
            }
            return result;
        } finally {
            conn.disconnect();
        }
    }

    private static SessionDetail realGetSessionDetail(String sessionId) throws Exception {
        HttpURLConnection conn = open("GET", PATH_SESSION_DETAIL, null, "sessionId", sessionId);
        try {
            JSONObject root = new JSONObject(readAll(conn.getInputStream()));
            return normalizeSessionDetail(unwrapData(root));
        } finally {
            conn.disconnect();
        }
    }

    private static StreamHandle realStreamChat(String sessionId, String prompt, StreamCallbacks callbacks) {
        final AtomicBoolean aborted = new AtomicBoolean(false);
        final AtomicBoolean finished = new AtomicBoolean(false);
        final HttpURLConnection[] holder = new HttpURLConnection[1];

        IO.execute(() -> {
            StringBuilder accumulated = new StringBuilder();
            List<String> suggestions = new ArrayList<>();
            try {
                JSONObject body = new JSONObject();
                body.put("sessionId", sessionId);
                body.put("question", prompt);
                body.put("stream", true);
                HttpURLConnection conn = open("POST", PATH_STREAM_CHAT, body.toString());
                holder[0] = conn;
                try (BufferedReader reader = new BufferedReader(
                        new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8))) {
                    String line;
                    while (!aborted.get() && (line = reader.readLine()) != null) {
                        String trimmed = line.trim();
                        if (!trimmed.startsWith("data:")) continue;
                        String event = trimmed.substring(5).trim();
                        if (event.isEmpty()) continue;
                        if ("[DONE]".equals(event)) break;
                        JSONObject payload;
                        try {
                            payload = new JSONObject(event);
                        } catch (JSONException notJson) {
                            accumulated.append(event);
                            postDelta(callbacks, event);
                            continue;
                        }
                        if (payload.has("error")) {
                            throw new IOException(payload.optString("error"));
                        }
                        if (payload.has("status")) {
                            postStatus(callbacks, payload.optString("status"));
                        }
                        String delta = payload.has("delta") ? payload.optString("delta") : payload.optString("content", "");
                        if (!delta.isEmpty()) {
                            accumulated.append(delta);
                            postDelta(callbacks, delta);
                        }
                        JSONArray sug = payload.optJSONArray("suggestions");
                        if (sug != null) {
                            suggestions.clear();
                            for (int i = 0; i < sug.length() && i < 4; i++) {
                                suggestions.add(sug.optString(i));
                            }
                        }
                        if (payload.optBoolean("done", false) || "done".equals(payload.optString("event"))) {
                            break;
                        }
                    }
                } finally {
                    conn.disconnect();
                }
                if (!aborted.get() && finished.compareAndSet(false, true)) {
                    final String content = accumulated.toString();
                    final List<String> finalSuggestions = suggestions;
                    MAIN.post(() -> callbacks.onDone(content, finalSuggestions));
                }
            } catch (Exception error) {
                if (!aborted.get() && finished.compareAndSet(false, true)) {
                    MAIN.post(() -> callbacks.onError(error));
                }
            }
        });

        return () -> {
            aborted.set(true);
            finished.set(true);
            HttpURLConnection conn = holder[0];
            if (conn != null) conn.disconnect();
        };
    }

    private static void postStatus(StreamCallbacks callbacks, String status) {
        MAIN.post(() -> callbacks.onStatus(status));
    }

    private static void postDelta(StreamCallbacks callbacks, String piece) {
        MAIN.post(() -> callbacks.onDelta(piece));
    }

    private static SessionDetail normalizeSessionDetail(JSONObject item) {
        SessionDetail detail = new SessionDetail();
        detail.id = item.optString("id", item.optString("sessionId", ""));
        detail.title = item.optString("title", "历史会话");
        detail.createdAt = item.optLong("createdAt", System.currentTimeMillis());
        detail.updatedAt = item.optLong("updatedAt", detail.createdAt);
        JSONArray messages = item.optJSONArray("messages");
        if (messages != null) {
            for (int i = 0; i < messages.length(); i++) {
                JSONObject raw = messages.optJSONObject(i);
                if (raw == null) continue;
                String role = raw.optString("role", "");
                if (!"user".equals(role) && !"assistant".equals(role)) continue;
                String content = raw.has("content") ? raw.optString("content") : raw.optString("text", "");
                long ts = raw.optLong("ts", raw.optLong("createdAt", raw.optLong("timestamp", System.currentTimeMillis())));
                Message message = new Message(role, content, ts);
                JSONArray sug = raw.optJSONArray("suggestions");
                if (sug != null) {
                    for (int j = 0; j < sug.length() && j < 4; j++) {
                        message.suggestions.add(sug.optString(j));
                    }
                }
                detail.messages.add(message);
            }
        }
        return detail;
    }

    // ===================== 5. 本地 Mock 实现 =====================

    private static final String MOCK_PREFS = "ejia_qa_mock_v1";
    private static final String MOCK_KEY_SESSIONS = "sessions";
    private static final String MOCK_KEY_SEEDED = "seeded";
    private static final int MOCK_MAX_SESSIONS = 30;

    private static android.content.Context appContext;

    /** 由原生智能问答页面在启动时调用一次，用于初始化 mock 存储。 */
    public static void init(android.content.Context context) {
        appContext = context.getApplicationContext();
    }

    private static android.content.SharedPreferences prefs() {
        return appContext.getSharedPreferences(MOCK_PREFS, android.content.Context.MODE_PRIVATE);
    }

    private static String uid() {
        return "s-" + UUID.randomUUID().toString().replace("-", "").substring(0, 10);
    }

    private static String titleFromPrompt(String prompt) {
        String clean = prompt == null ? "" : prompt.replaceAll("\\s+", " ").trim();
        if (clean.isEmpty()) return "新会话";
        return clean.length() <= 18 ? clean : clean.substring(0, 18) + "…";
    }

    static String stripMarkdown(String raw) {
        if (raw == null) return "";
        return raw.replaceAll("(?m)^#{1,4}\\s*", "")
                .replaceAll("(?m)^[-•]\\s+", "")
                .replaceAll("(?m)^\\d+[.、]\\s+", "")
                .replace("**", "")
                .replace("`", "")
                .replaceAll("\\s+", " ")
                .trim();
    }

    private static String sessionPreview(SessionDetail session) {
        for (int i = session.messages.size() - 1; i >= 0; i--) {
            String text = stripMarkdown(session.messages.get(i).content);
            if (!text.isEmpty()) return text.length() > 90 ? text.substring(0, 90) : text;
        }
        return "暂无对话内容";
    }

    private static JSONObject toJson(SessionDetail session) throws JSONException {
        JSONObject obj = new JSONObject();
        obj.put("id", session.id);
        obj.put("title", session.title);
        obj.put("createdAt", session.createdAt);
        obj.put("updatedAt", session.updatedAt);
        JSONArray messages = new JSONArray();
        for (Message message : session.messages) {
            JSONObject m = new JSONObject();
            m.put("role", message.role);
            m.put("content", message.content);
            m.put("ts", message.ts);
            if (message.suggestions != null && !message.suggestions.isEmpty()) {
                JSONArray sug = new JSONArray();
                for (String s : message.suggestions) sug.put(s);
                m.put("suggestions", sug);
            }
            if (message.stopped) m.put("stopped", true);
            messages.put(m);
        }
        obj.put("messages", messages);
        return obj;
    }

    private static SessionDetail fromJson(JSONObject obj) {
        SessionDetail session = new SessionDetail();
        session.id = obj.optString("id", "");
        session.title = obj.optString("title", "新会话");
        session.createdAt = obj.optLong("createdAt", System.currentTimeMillis());
        session.updatedAt = obj.optLong("updatedAt", session.createdAt);
        JSONArray messages = obj.optJSONArray("messages");
        if (messages != null) {
            for (int i = 0; i < messages.length(); i++) {
                JSONObject m = messages.optJSONObject(i);
                if (m == null) continue;
                Message message = new Message(m.optString("role"), m.optString("content"), m.optLong("ts", 0));
                message.stopped = m.optBoolean("stopped", false);
                JSONArray sug = m.optJSONArray("suggestions");
                if (sug != null) {
                    for (int j = 0; j < sug.length(); j++) message.suggestions.add(sug.optString(j));
                }
                session.messages.add(message);
            }
        }
        return session;
    }

    private static List<SessionDetail> mockReadStore() {
        List<SessionDetail> sessions = new ArrayList<>();
        try {
            String raw = prefs().getString(MOCK_KEY_SESSIONS, "");
            if (raw == null || raw.isEmpty()) return sessions;
            JSONArray array = new JSONArray(raw);
            for (int i = 0; i < array.length(); i++) {
                JSONObject obj = array.optJSONObject(i);
                if (obj != null) {
                    SessionDetail session = fromJson(obj);
                    if (!session.id.isEmpty()) sessions.add(session);
                }
            }
        } catch (Exception ignored) {
        }
        return sessions;
    }

    private static void mockWriteStore(List<SessionDetail> sessions) {
        sessions.sort((a, b) -> Long.compare(b.updatedAt, a.updatedAt));
        JSONArray array = new JSONArray();
        try {
            for (int i = 0; i < sessions.size() && i < MOCK_MAX_SESSIONS; i++) {
                array.put(toJson(sessions.get(i)));
            }
            prefs().edit().putString(MOCK_KEY_SESSIONS, array.toString()).apply();
        } catch (Exception ignored) {
        }
    }

    private static void mockSeedIfNeeded() {
        if (prefs().getBoolean(MOCK_KEY_SEEDED, false)) return;
        if (mockReadStore().isEmpty()) {
            mockWriteStore(buildSeedSessions());
        }
        prefs().edit().putBoolean(MOCK_KEY_SEEDED, true).apply();
    }

    private static List<SessionDetail> buildSeedSessions() {
        List<SessionDetail> sessions = new ArrayList<>();

        long firstTs = System.currentTimeMillis() - 2L * 24 * 3600 * 1000;
        SessionDetail first = new SessionDetail();
        first.id = "seed-travel";
        first.title = "差旅报销需要准备哪些材料？";
        first.createdAt = firstTs;
        first.updatedAt = firstTs + 2 * 60 * 1000;
        first.messages.add(new Message("user", "差旅报销需要准备哪些材料？", firstTs));
        Message firstReply = new Message("assistant",
                "**差旅报销的核心材料如下：**\n\n- 出差审批单（已在审批中心通过）\n- 交通票据：高铁票 / 机票行程单、登机牌\n- 住宿发票及酒店消费明细\n- 客户拜访纪要或会议签到记录\n\n**办理路径**\n工作台 → 费用报销 → 选择「差旅费」→ 关联出差申请 → 上传票据 → 提交部门负责人审批。\n\n建议在费用发生后 30 天内提交，电子发票请保留 PDF 原件。",
                firstTs + 2 * 60 * 1000);
        firstReply.suggestions.add("报销标准是多少？");
        firstReply.suggestions.add("发票抬头怎么填？");
        first.messages.add(firstReply);
        sessions.add(first);

        long secondTs = System.currentTimeMillis() - 5L * 24 * 3600 * 1000;
        SessionDetail second = new SessionDetail();
        second.id = "seed-review";
        second.title = "帮我梳理本周工作复盘思路";
        second.createdAt = secondTs;
        second.updatedAt = secondTs + 2 * 60 * 1000;
        second.messages.add(new Message("user", "帮我梳理一下本周工作复盘的思路。", secondTs));
        Message secondReply = new Message("assistant",
                "可以把本周复盘分成三个部分来写：\n\n**1. 目标回顾**\n对照周初计划，说明完成了什么、哪些事项延期。\n\n**2. 关键成果**\n用数据或具体结果描述贡献，例如客户覆盖数、方案通过率、流程提效情况。\n\n**3. 下周计划**\n聚焦最重要的 2–3 件事，并标注需要协同的资源。\n\n如果你愿意补充本周的 3 个关键事项，我可以直接帮你整理成一份完整周报。",
                secondTs + 2 * 60 * 1000);
        secondReply.suggestions.add("生成更简洁的版本");
        secondReply.suggestions.add("如何量化本周成果？");
        second.messages.add(secondReply);
        sessions.add(second);

        return sessions;
    }

    private static SessionDetail mockCreateSession() {
        SessionDetail detail = new SessionDetail();
        detail.id = uid();
        detail.title = "新会话";
        detail.createdAt = System.currentTimeMillis();
        detail.updatedAt = detail.createdAt;
        return detail;
    }

    private static List<SessionSummary> mockListSessions() {
        mockSeedIfNeeded();
        List<SessionDetail> sessions = mockReadStore();
        sessions.sort((a, b) -> Long.compare(b.updatedAt, a.updatedAt));
        List<SessionSummary> result = new ArrayList<>();
        for (SessionDetail session : sessions) {
            SessionSummary summary = new SessionSummary();
            summary.id = session.id;
            summary.title = session.title;
            summary.updatedAt = session.updatedAt;
            summary.preview = sessionPreview(session);
            summary.turns = Math.max(1, (int) Math.ceil(session.messages.size() / 2.0));
            result.add(summary);
        }
        return result;
    }

    private static SessionDetail mockGetSessionDetail(String sessionId) {
        mockSeedIfNeeded();
        for (SessionDetail session : mockReadStore()) {
            if (session.id.equals(sessionId)) return session;
        }
        throw new IllegalStateException("SESSION_NOT_FOUND");
    }

    private static StreamHandle mockStreamChat(String sessionId, String prompt, StreamCallbacks callbacks) {
        mockSeedIfNeeded();
        String cleanPrompt = prompt == null ? "" : prompt.trim();
        String[] reply = buildMockReply(cleanPrompt);
        String fullText = reply[0];
        List<String> suggestions = new ArrayList<>();
        for (int i = 1; i < reply.length; i++) suggestions.add(reply[i]);

        List<SessionDetail> sessions = mockReadStore();
        SessionDetail session = null;
        for (SessionDetail s : sessions) {
            if (s.id.equals(sessionId)) {
                session = s;
                break;
            }
        }
        if (session == null) {
            session = new SessionDetail();
            session.id = sessionId;
            session.title = titleFromPrompt(cleanPrompt);
            session.createdAt = System.currentTimeMillis();
            session.updatedAt = session.createdAt;
            sessions.add(session);
        }
        if (session.messages.isEmpty()) {
            session.title = titleFromPrompt(cleanPrompt);
            session.createdAt = System.currentTimeMillis();
        }
        long timestamp = System.currentTimeMillis();
        Message userMessage = new Message("user", cleanPrompt, timestamp);
        Message assistantMessage = new Message("assistant", "", timestamp);
        session.messages.add(userMessage);
        session.messages.add(assistantMessage);
        session.updatedAt = timestamp;
        mockWriteStore(sessions);

        final SessionDetail finalSession = session;
        final AtomicBoolean stopped = new AtomicBoolean(false);
        final Runnable[] task = new Runnable[1];

        Runnable persist = () -> {
            finalSession.updatedAt = System.currentTimeMillis();
            List<SessionDetail> latest = mockReadStore();
            boolean replaced = false;
            for (int i = 0; i < latest.size(); i++) {
                if (latest.get(i).id.equals(finalSession.id)) {
                    latest.set(i, finalSession);
                    replaced = true;
                    break;
                }
            }
            if (!replaced) latest.add(finalSession);
            mockWriteStore(latest);
        };

        task[0] = () -> {
            if (stopped.get()) return;
            MAIN.postDelayed(() -> {
                if (!stopped.get()) callbacks.onStatus("正在检索企业知识库…");
            }, 280);
            MAIN.postDelayed(() -> {
                if (stopped.get()) return;
                final int[] position = {0};
                final Runnable[] nextChunk = new Runnable[1];
                nextChunk[0] = () -> {
                    if (stopped.get()) return;
                    if (position[0] >= fullText.length()) {
                        assistantMessage.content = fullText;
                        assistantMessage.suggestions = new ArrayList<>(suggestions);
                        persist.run();
                        callbacks.onDone(fullText, assistantMessage.suggestions);
                        return;
                    }
                    int remaining = fullText.length() - position[0];
                    int chunkSize = Math.min(remaining, 1 + (int) (Math.random() * 4));
                    String piece = fullText.substring(position[0], position[0] + chunkSize);
                    position[0] += chunkSize;
                    assistantMessage.content += piece;
                    callbacks.onDelta(piece);
                    if (position[0] >= fullText.length()) {
                        MAIN.postDelayed(nextChunk[0], 70);
                    } else {
                        MAIN.postDelayed(nextChunk[0], 18 + (int) (Math.random() * 26));
                    }
                };
                nextChunk[0].run();
            }, 620);
        };
        task[0].run();

        return () -> {
            if (stopped.getAndSet(true)) return;
            MAIN.removeCallbacksAndMessages(null);
            if (assistantMessage.content.trim().isEmpty()) {
                finalSession.messages.remove(assistantMessage);
            } else {
                assistantMessage.stopped = true;
            }
            persist.run();
        };
    }

    private static boolean containsText(String text, String keyword) {
        return text != null && text.contains(keyword);
    }

    private static String[] buildMockReply(String prompt) {
        String text = prompt == null ? "" : prompt.replaceAll("\\s+", " ").trim();

        if (containsText(text, "你好") || containsText(text, "你是谁") || containsText(text, "能做什么") || containsText(text, "能做些什么") || containsText(text, "推荐几个常用")) {
            return new String[]{
                    "你好，我是员工智能助手。你可以把我看作一位熟悉企业内部信息的办公搭档。\n\n**我目前擅长：**\n- 查询制度与流程，例如报销、请假、会议预订\n- 整理工作材料，例如周报、复盘、汇报提纲\n- 快速理解公司动态与市场信息\n\n你可以直接用自然语言提问，也可以点击欢迎页的快捷问题开始体验。",
                    "差旅报销需要准备哪些材料？", "帮我写一份本周工作周报"
            };
        }
        if (containsText(text, "报销标准") || containsText(text, "标准是多少") || containsText(text, "差旅标准")) {
            return new String[]{
                    "**差旅费用标准（演示口径）**\n\n- **市内交通**：实报实销，单笔原则上不超过 300 元\n- **高铁 / 动车**：二等座；超过 4 小时可申请一等座\n- **住宿**：一线城市不超过 650 元 / 晚，其他城市不超过 480 元 / 晚\n- **餐补**：出差期间 100 元 / 天\n\n超出标准的部分需要部门负责人特批。以上为演示数据，实际以公司最新制度为准。",
                    "发票抬头怎么填？", "在哪里提交报销？"
            };
        }
        if (containsText(text, "抬头") || containsText(text, "发票")) {
            return new String[]{
                    "发票抬头请填写公司全称与统一社会信用代码。你可以在 **员工 → 我的 → 账号与服务 → 开票信息** 中一键复制抬头信息。\n\n上传时请注意：电子发票保留 PDF 原件，住宿发票需同时提供消费明细；票据抬头错误会被财务退回。",
                    "报销的办理路径是什么？", "报销多久能到账？"
            };
        }
        if (containsText(text, "多久能到账") || containsText(text, "到账")) {
            return new String[]{
                    "报销单提交后会依次经过 **部门负责人 → 财务审核 → 出纳付款**。材料齐全的情况下，通常在审批完成后 **3–5 个工作日** 到账。\n\n可在「工作台 → 费用报销 → 我的报销」查看当前节点。演示数据仅供参考。",
                    "报销标准是多少？"
            };
        }
        if (containsText(text, "报销") || containsText(text, "差旅") || containsText(text, "费用")) {
            return new String[]{
                    "**差旅报销需要准备这些材料：**\n\n- **出差审批单**：已在「工作台 → 审批中心」提交并通过\n- **交通票据**：高铁票 / 机票行程单与登机牌\n- **住宿发票**：酒店发票及消费明细，抬头为公司全称\n- **拜访记录**：客户拜访纪要或会议签到单\n- **支付凭证**：个人垫付的支付记录\n\n**办理路径**\n工作台 → 费用报销 → 选择「差旅费」→ 关联出差申请 → 上传票据 → 提交部门负责人审批。\n\n建议在费用发生后 30 天内提交；电子发票请上传 PDF 原件。",
                    "报销标准是多少？", "发票抬头怎么填？"
            };
        }
        if (containsText(text, "请假") || containsText(text, "年假") || containsText(text, "休假") || containsText(text, "审批")) {
            return new String[]{
                    "**请假申请流程**\n\n1. 打开「工作台 → 审批中心」，选择对应假期类型\n2. 填写请假时间、事由及工作交接人\n3. 提交后由直属负责人审批，超过 3 天需二级审批\n4. 审批通过后，考勤系统会自动同步\n\n**提醒**：年假建议提前 2 个工作日申请；病假需在返岗后补充相关证明材料。当前演示账号剩余年假为 7.5 天。",
                    "请假需要谁审批？", "年假可以跨年吗？"
            };
        }
        if (containsText(text, "谁审批")) {
            return new String[]{
                    "请假审批人根据请假时长确定：\n\n- **1–3 天**：直属部门负责人审批\n- **超过 3 天**：部门负责人 + 分管领导审批\n- **连续 5 天及以上**：需人力资源部备案\n\n你可以在提交页面看到完整审批链路。",
                    "请假申请流程是什么？"
            };
        }
        if (containsText(text, "跨年") && containsText(text, "年假")) {
            return new String[]{
                    "年假原则上应在当年度内安排完成。确因工作原因未休完的，经部门负责人与人力资源部确认后，可结转至次年第一季度使用。\n\n具体可联系人力资源部何佳（分机 8405）确认。",
                    "请假申请流程是什么？"
            };
        }
        if (containsText(text, "周报") || containsText(text, "总结") || containsText(text, "复盘") || containsText(text, "汇报")) {
            if (containsText(text, "简洁")) {
                return new String[]{
                        "**本周工作（精简版）**\n\n1. 完成 3 家重点机构客户回访，形成 2 份需求纪要\n2. 推进客户资产配置方案评审，已完成初稿\n3. 配合部门完成年度经营数据复核\n\n**下周重点**\n- 完成客户方案终稿并提交评审\n- 跟进 2 个待落地项目\n\n把上方内容补充具体数字，即可直接同步给负责人。",
                        "如何量化本周成果？"
                };
            }
            if (containsText(text, "量化") || containsText(text, "成果")) {
                return new String[]{
                        "量化成果可以从 **数量、效率、质量、客户反馈** 四个维度展开：\n\n- **数量**：完成拜访 / 输出方案 / 协同项目的具体数量\n- **效率**：流程耗时缩短多少、重复工作减少多少\n- **质量**：一次通过率、错误率、返工次数\n- **客户反馈**：满意度、复购或转介绍情况\n\n例如把「拜访了客户」改写为「完成 3 家机构客户回访，达成 2 项后续合作意向」。",
                        "帮我写一份本周工作周报", "生成更简洁的版本"
                };
            }
            return new String[]{
                    "当然可以。这里是一份可直接套用的周报框架：\n\n**一、本周完成**\n- 关键任务 1：结果 + 数据\n- 关键任务 2：结果 + 数据\n- 临时协同事项\n\n**二、问题与思考**\n- 遇到的阻碍（一句话说明）\n- 已采取的解决方案\n\n**三、下周计划**\n- 最重要的一件事\n- 需要协同的资源\n- 预计完成时间\n\n如果你告诉我本周做了哪 3 件最重要的事，我可以把这份框架扩写成完整周报。",
                    "生成更简洁的版本", "如何量化本周成果？"
            };
        }
        if (containsText(text, "上证") || containsText(text, "指数") || containsText(text, "大盘") || containsText(text, "行情") || containsText(text, "股市")) {
            if (containsText(text, "点评") || containsText(text, "解读")) {
                return new String[]{
                        "**市场点评（演示）**\n\n12 月 16 日，上证指数收于 3,462.18 点，小幅上涨 0.36%，全天维持震荡偏强格局。成交额较前一交易日温和放大，说明资金风险偏好有所回升。\n\n结构上，高股息与科技成长方向表现相对活跃。短期建议关注成交量能否持续放大，以及权重板块的接力情况。以上内容为固定演示数据，不构成投资建议。",
                        "今天有哪些值得关注的方向？"
                };
            }
            if (containsText(text, "方向") || containsText(text, "关注")) {
                return new String[]{
                        "结合今日演示行情，可以重点观察三个方向：\n\n- **高股息资产**：在震荡环境中具备防御属性\n- **科技成长**：关注成交活跃度与产业催化\n- **顺周期板块**：留意政策预期与盈利修复节奏\n\n建议结合自身风险承受能力评估，不追涨、不重仓单一方向。演示内容不构成投资建议。",
                        "帮我写一段市场点评"
                };
            }
            return new String[]{
                    "**12 月 16 日市场简报（演示数据）**\n\n- **上证指数**：3,462.18 点，上涨 12.47 点，涨幅 **+0.36%**\n- **今开**：3,451.02 点\n- **盘中最高**：3,462.75 点\n- **成交额**：4,286 亿元\n\n整体呈现窄幅震荡、尾盘小幅走强的特征。以上为固定演示数据，不构成任何投资建议。",
                    "今天有哪些值得关注的方向？", "帮我写一段市场点评"
            };
        }
        if (containsText(text, "新闻") || containsText(text, "动态") || containsText(text, "公告") || containsText(text, "摘要")) {
            return new String[]{
                    "**近期公司新闻摘要**\n\n- **12.16**：公司召开 2026 年度工作会议，部署客户服务、数字办公与人才建设等重点任务。\n- **12.15**：员工平台升级，智能问答助手正式上线，支持会话管理与流式回答。\n- **12.12**：第四届员工运动季收官，超过 600 名员工参与。\n- **12.10**：发布年末信息安全防护提示，请及时完成终端安全检查。\n\n想看哪一条的详细内容，可以继续告诉我。新闻内容为固定演示数据。",
                    "帮我提炼成三点摘要", "最近有哪些员工活动？"
            };
        }
        if (containsText(text, "员工活动") || containsText(text, "活动")) {
            return new String[]{
                    "近期员工活动包括：\n\n- **12月18日 13:30**：2026 年度投资策略会，国际会议中心主会场\n- **12月20日 09:00**：冬日健康跑，滨江绿道东门集合\n- **12月23日 14:00**：AI 办公效率工作坊，16F 创新空间\n\n你可以在 员工「消息」页加入活动提醒。",
                    "今天公司有什么新闻？"
            };
        }
        if (containsText(text, "会议") || containsText(text, "会议室") || containsText(text, "预订")) {
            return new String[]{
                    "**会议室预订方式**\n\n1. 打开「工作台 → 会议预订」\n2. 选择日期、时段与参会人数\n3. 系统会展示可用会议室并自动避开冲突\n4. 确认后向参会人发送会议邀请\n\n18F 明德会议室与 20F 清风会议室今天下午仍有余量。演示数据仅供参考。",
                    "查看我今天的日程", "如何预订会议室？"
            };
        }
        if (containsText(text, "日程") || containsText(text, "今天安排")) {
            return new String[]{
                    "你今天有 3 项日程：\n\n- **10:00** 财富管理部周会 · 18F 明德会议室\n- **14:30** 年度述职沟通 · 20F 清风会议室\n- **16:00** 客户方案线上评审 · 员工会议\n\n最近一项从 16:00 开始，建议提前 10 分钟检查会议材料。",
                    "帮我写一份今日工作清单"
            };
        }
        if (containsText(text, "清单")) {
            return new String[]{
                    "**今日工作清单建议**\n\n- [ ] 09:30 整理客户回访纪要并发送给团队\n- [ ] 11:00 核对 Q4 客户经营数据\n- [ ] 14:20 准备年度述职材料\n- [ ] 15:50 进入客户方案线上评审\n- [ ] 17:30 汇总今日进展，更新周报\n\n完成每项后及时记录关键结论，下班前用 10 分钟复盘。",
                    "帮我写一份本周工作周报"
            };
        }
        return new String[]{
                "我理解你想了解「" + titleFromPrompt(text) + "」。\n\n这个演示版本内置了制度流程、办公写作和公司资讯等固定知识，当前没有检索到完全匹配的条目。你可以尝试这样问：\n\n- 「差旅报销需要哪些材料？」\n- 「帮我写一份本周工作周报」\n- 「今天上证指数表现如何？」\n- 「公司最近有什么新闻？」\n\n也可以补充更多背景信息，我会把回答组织得更具体。",
                "差旅报销需要准备哪些材料？", "帮我写一份本周工作周报"
        };
    }
}
