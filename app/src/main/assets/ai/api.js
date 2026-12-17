/**
 * H5 智能问答 · 服务端接口层
 *
 * 本文件是 H5 与服务端契约的唯一耦合点，上层 app.js 只调用这里暴露的 4 个方法：
 *   1. QaApi.streamChat(options)        SSE 流式问答接口
 *   2. QaApi.listSessions()             历史记录列表查询接口
 *   3. QaApi.getSessionDetail(id)       指定会话详情查询接口
 *   4. QaApi.createSession()            新建会话接口
 *
 * 服务端尚未就绪时 CONFIG.useMock = true，走文件末尾的本地 mock 实现；
 * 联调时只需：
 *   1) 把 CONFIG.useMock 改为 false；
 *   2) 修改 CONFIG.baseUrl / endpoints / headers（鉴权）；
 *   3) 按服务端实际字段调整 real* 方法中的 normalize* 映射。
 *
 * 统一后的数据结构：
 *   会话摘要 SessionSummary = { id, title, updatedAt, preview, turns }
 *   会话详情 SessionDetail  = { id, title, createdAt, updatedAt, messages }
 *   消息     Message        = { role: "user" | "assistant", content, ts, suggestions? }
 *
 * SSE 约定（真实接口与 mock 使用同一组回调）：
 *   请求：POST streamChat，JSON body { sessionId, question, stream: true }
 *   响应：text/event-stream，每个事件一行 data: <json>，事件之间空行分隔
 *     data: {"status":"正在检索企业知识库…"}   更新思考状态文案
 *     data: {"delta":"增量文本"}                追加回答内容
 *     data: {"suggestions":["追问1","追问2"]}   可选，结束时的推荐追问
 *     data: [DONE]                             流结束
 *   也兼容 {"done":true} 或 {"event":"done"} 作为结束标记。
 */
(function (global) {
  "use strict";

  // ===================== 1. 服务端配置（联调时主要改这里） =====================
  var CONFIG = {
    useMock: true,
    baseUrl: "https://your-server.example.com",
    endpoints: {
      streamChat: "/api/qa/chat/stream",
      listSessions: "/api/qa/sessions",
      getSessionDetail: "/api/qa/sessions/{sessionId}",
      createSession: "/api/qa/sessions"
    },
    timeout: 20000
  };

  function buildHeaders() {
    var headers = { "Content-Type": "application/json" };
    // 如服务端需要登录态，在这里统一补充，例如：
    // headers.Authorization = "Bearer " + getToken();
    return headers;
  }

  function buildUrl(path, params) {
    var url = CONFIG.baseUrl + path;
    if (params) {
      Object.keys(params).forEach(function (key) {
        url = url.replace("{" + key + "}", encodeURIComponent(String(params[key])));
      });
    }
    return url;
  }

  // ===================== 2. 真实接口实现 =====================

  function requestJson(method, path, body, params) {
    var options = {
      method: method,
      headers: buildHeaders()
    };
    if (body !== undefined) {
      options.body = JSON.stringify(body);
    }
    return fetch(buildUrl(path, params), options).then(function (res) {
      if (!res.ok) {
        throw new Error("HTTP " + res.status);
      }
      return res.json();
    }).then(unwrapData);
  }

  // 兼容服务端常见的 { code, message, data } 包装；若服务端直接返回数据则原样返回。
  function unwrapData(payload) {
    if (payload && typeof payload === "object" && !Array.isArray(payload) && "data" in payload) {
      return payload.data;
    }
    return payload;
  }

  function normalizeMessage(raw) {
    if (!raw || (raw.role !== "user" && raw.role !== "assistant")) return null;
    var content = raw.content !== undefined ? raw.content : raw.text;
    return {
      role: raw.role,
      content: String(content || ""),
      ts: Number(raw.ts || raw.createdAt || raw.timestamp) || Date.now(),
      suggestions: Array.isArray(raw.suggestions) ? raw.suggestions.slice(0, 4) : undefined
    };
  }

  function normalizeSessionDetail(raw) {
    var item = raw || {};
    var messages = (Array.isArray(item.messages) ? item.messages : [])
      .map(normalizeMessage)
      .filter(Boolean);
    var createdAt = Number(item.createdAt) || Date.now();
    return {
      id: String(item.id !== undefined ? item.id : item.sessionId || ""),
      title: String(item.title || "历史会话").slice(0, 40),
      createdAt: createdAt,
      updatedAt: Number(item.updatedAt) || createdAt,
      messages: messages
    };
  }

  function normalizeSessionSummary(raw) {
    var item = raw || {};
    var updatedAt = Number(item.updatedAt || item.updateTime) || Date.now();
    var preview = item.preview;
    if (!preview) {
      preview = item.lastMessage ? stripMarkdown(item.lastMessage).slice(0, 90) : "暂无对话内容";
    }
    return {
      id: String(item.id !== undefined ? item.id : item.sessionId || ""),
      title: String(item.title || "历史会话").slice(0, 40),
      updatedAt: updatedAt,
      preview: String(preview),
      turns: Math.max(1, Number(item.turns || item.messageCount && Math.ceil(item.messageCount / 2)) || 1)
    };
  }

  function realCreateSession() {
    return requestJson("POST", CONFIG.endpoints.createSession, {}).then(function (raw) {
      var data = raw || {};
      var createdAt = Number(data.createdAt) || Date.now();
      return {
        id: String(data.id !== undefined ? data.id : data.sessionId || ""),
        title: String(data.title || "新会话"),
        createdAt: createdAt,
        updatedAt: Number(data.updatedAt) || createdAt,
        messages: []
      };
    });
  }

  function realListSessions() {
    return requestJson("GET", CONFIG.endpoints.listSessions).then(function (raw) {
      var list = Array.isArray(raw) ? raw : (raw && Array.isArray(raw.list) ? raw.list : (raw && Array.isArray(raw.records) ? raw.records : []));
      return list.map(normalizeSessionSummary).filter(function (item) {
        return !!item.id;
      });
    });
  }

  function realGetSessionDetail(sessionId) {
    return requestJson("GET", CONFIG.endpoints.getSessionDetail, undefined, { sessionId: sessionId })
      .then(normalizeSessionDetail);
  }

  function realStreamChat(options) {
    var aborted = false;
    var controller = typeof AbortController !== "undefined" ? new AbortController() : null;
    var accumulated = "";
    var suggestions = [];
    var finished = false;

    function finish() {
      if (finished || aborted) return;
      finished = true;
      if (options.onDone) options.onDone({ content: accumulated, suggestions: suggestions });
    }

    function fail(error) {
      if (finished || aborted) return;
      finished = true;
      if (options.onError) options.onError(error);
    }

    function handleEvent(eventData) {
      if (aborted || finished) return;
      var text = String(eventData || "").trim();
      if (!text) return;
      if (text === "[DONE]") {
        finish();
        return;
      }
      var payload;
      try {
        payload = JSON.parse(text);
      } catch (error) {
        // 非 JSON 时按纯文本增量处理。
        accumulated += text;
        if (options.onDelta) options.onDelta(text);
        return;
      }
      if (payload.error) {
        fail(new Error(String(payload.error)));
        return;
      }
      if (payload.status) {
        if (options.onStatus) options.onStatus(String(payload.status));
      }
      var delta = payload.delta !== undefined ? payload.delta : payload.content;
      if (delta !== undefined && delta !== null) {
        var piece = String(delta);
        if (piece) {
          accumulated += piece;
          if (options.onDelta) options.onDelta(piece);
        }
      }
      if (Array.isArray(payload.suggestions)) {
        suggestions = payload.suggestions.slice(0, 4);
      }
      if (payload.done === true || payload.event === "done") {
        finish();
      }
    }

    function consumeBuffer(buffer) {
      // SSE 事件之间以空行分隔；同时兼容 \r\n。
      var parts = buffer.replace(/\r\n/g, "\n").split("\n\n");
      var rest = parts.pop();
      parts.forEach(function (block) {
        block.split("\n").forEach(function (line) {
          var trimmed = line.trim();
          if (trimmed.indexOf("data:") === 0) {
            handleEvent(trimmed.slice(5));
          }
        });
      });
      return rest;
    }

    var requestOptions = {
      method: "POST",
      headers: buildHeaders(),
      body: JSON.stringify({
        sessionId: options.sessionId,
        question: options.prompt,
        stream: true
      })
    };
    if (controller) requestOptions.signal = controller.signal;

    fetch(buildUrl(CONFIG.endpoints.streamChat), requestOptions)
      .then(function (res) {
        if (!res.ok) throw new Error("HTTP " + res.status);
        if (!res.body || typeof res.body.getReader !== "function") {
          return res.text();
        }
        var reader = res.body.getReader();
        var decoder = typeof TextDecoder !== "undefined" ? new TextDecoder("utf-8") : null;
        var buffer = "";

        function pump() {
          if (aborted || finished) return Promise.resolve();
          return reader.read().then(function (chunk) {
            if (aborted || finished) return;
            if (chunk.done) {
              buffer = consumeBuffer(buffer + "\n\n");
              if (buffer.trim()) consumeBuffer(buffer + "\n\n");
              finish();
              return;
            }
            var text = decoder ? decoder.decode(chunk.value, { stream: true }) : String.fromCharCode.apply(null, chunk.value);
            buffer = consumeBuffer(buffer + text);
            return pump();
          });
        }
        return pump();
      })
      .then(function (text) {
        if (typeof text === "string") {
          consumeBuffer(text + "\n\n");
          finish();
        }
      })
      .catch(function (error) {
        if (aborted) return;
        fail(error);
      });

    return {
      abort: function () {
        if (finished) return;
        aborted = true;
        finished = true;
        if (controller) controller.abort();
      }
    };
  }

  // ===================== 3. 本地 Mock 实现（服务端未就绪时使用） =====================

  var MOCK_STORE_KEY = "ejia.ai.mock.sessions.v2";
  var MOCK_SEED_KEY = "ejia.ai.mock.seeded.v2";
  var MOCK_MAX_SESSIONS = 30;

  function now() {
    return Date.now();
  }

  function uid() {
    return now().toString(36) + Math.random().toString(36).slice(2, 8);
  }

  function titleFromPrompt(prompt) {
    var clean = String(prompt || "").replace(/\s+/g, " ").trim();
    if (clean.length <= 18) return clean || "新会话";
    return clean.slice(0, 18) + "…";
  }

  function stripMarkdown(raw) {
    return String(raw || "")
      .replace(/^#{1,4}\s*/gm, "")
      .replace(/^[-•]\s+/gm, "")
      .replace(/^\d+[.、]\s+/gm, "")
      .replace(/\*\*/g, "")
      .replace(/`/g, "")
      .replace(/\n+/g, " ")
      .replace(/\s+/g, " ")
      .trim();
  }

  function sessionPreview(session) {
    var messages = session.messages || [];
    for (var i = messages.length - 1; i >= 0; i--) {
      var text = stripMarkdown(messages[i].content);
      if (text) return text.slice(0, 90);
    }
    return "暂无对话内容";
  }

  function clone(value) {
    return JSON.parse(JSON.stringify(value));
  }

  function mockReadStore() {
    try {
      var raw = localStorage.getItem(MOCK_STORE_KEY);
      if (!raw) return [];
      var parsed = JSON.parse(raw);
      if (!Array.isArray(parsed)) return [];
      return parsed.filter(function (item) {
        return item && typeof item.id === "string" && Array.isArray(item.messages);
      });
    } catch (error) {
      return [];
    }
  }

  function mockWriteStore(sessions) {
    try {
      localStorage.setItem(MOCK_STORE_KEY, JSON.stringify(sessions.slice(0, MOCK_MAX_SESSIONS)));
    } catch (error) {
      // 存储不可用时 mock 仅在当前页面生命周期内有效。
    }
  }

  function mockSeedIfNeeded() {
    try {
      if (localStorage.getItem(MOCK_SEED_KEY)) return;
      if (mockReadStore().length === 0) {
        mockWriteStore(buildSeedSessions());
      }
      localStorage.setItem(MOCK_SEED_KEY, "1");
    } catch (error) {
      // Ignore storage failures.
    }
  }

  function buildSeedSessions() {
    var first = new Date();
    first.setDate(first.getDate() - 2);
    first.setHours(10, 26, 0, 0);
    var firstTs = first.getTime();

    var second = new Date();
    second.setDate(second.getDate() - 5);
    second.setHours(15, 42, 0, 0);
    var secondTs = second.getTime();

    return [
      {
        id: "seed-travel",
        title: "差旅报销需要准备哪些材料？",
        createdAt: firstTs,
        updatedAt: firstTs + 2 * 60 * 1000,
        messages: [
          { role: "user", content: "差旅报销需要准备哪些材料？", ts: firstTs },
          {
            role: "assistant",
            content:
              "**差旅报销的核心材料如下：**\n\n- 出差审批单（已在审批中心通过）\n- 交通票据：高铁票 / 机票行程单、登机牌\n- 住宿发票及酒店消费明细\n- 客户拜访纪要或会议签到记录\n\n**办理路径**\n工作台 → 费用报销 → 选择「差旅费」→ 关联出差申请 → 上传票据 → 提交部门负责人审批。\n\n建议在费用发生后 30 天内提交，电子发票请保留 PDF 原件。",
            ts: firstTs + 2 * 60 * 1000,
            suggestions: ["报销标准是多少？", "发票抬头怎么填？"]
          }
        ]
      },
      {
        id: "seed-review",
        title: "帮我梳理本周工作复盘思路",
        createdAt: secondTs,
        updatedAt: secondTs + 2 * 60 * 1000,
        messages: [
          { role: "user", content: "帮我梳理一下本周工作复盘的思路。", ts: secondTs },
          {
            role: "assistant",
            content:
              "可以把本周复盘分成三个部分来写：\n\n**1. 目标回顾**\n对照周初计划，说明完成了什么、哪些事项延期。\n\n**2. 关键成果**\n用数据或具体结果描述贡献，例如客户覆盖数、方案通过率、流程提效情况。\n\n**3. 下周计划**\n聚焦最重要的 2–3 件事，并标注需要协同的资源。\n\n如果你愿意补充本周的 3 个关键事项，我可以直接帮你整理成一份完整周报。",
            ts: secondTs + 2 * 60 * 1000,
            suggestions: ["生成更简洁的版本", "如何量化本周成果？"]
          }
        ]
      }
    ];
  }

  function mockCreateSession() {
    return Promise.resolve({
      id: "s-" + uid(),
      title: "新会话",
      createdAt: now(),
      updatedAt: now(),
      messages: []
    });
  }

  function mockListSessions() {
    mockSeedIfNeeded();
    var sessions = mockReadStore().slice();
    sessions.sort(function (a, b) {
      return (Number(b.updatedAt) || 0) - (Number(a.updatedAt) || 0);
    });
    return Promise.resolve(
      sessions.map(function (session) {
        var messages = session.messages || [];
        return {
          id: session.id,
          title: String(session.title || "历史会话").slice(0, 40),
          updatedAt: Number(session.updatedAt) || now(),
          preview: sessionPreview(session),
          turns: Math.max(1, Math.ceil(messages.length / 2))
        };
      })
    );
  }

  function mockGetSessionDetail(sessionId) {
    mockSeedIfNeeded();
    var sessions = mockReadStore();
    for (var i = 0; i < sessions.length; i++) {
      if (sessions[i].id === sessionId) {
        return Promise.resolve(normalizeSessionDetail(clone(sessions[i])));
      }
    }
    return Promise.reject(new Error("SESSION_NOT_FOUND"));
  }

  function mockStreamChat(options) {
    mockSeedIfNeeded();
    var sessionId = options.sessionId;
    var prompt = String(options.prompt || "").trim();
    var reply = buildMockReply(prompt);
    var sessions = mockReadStore();
    var session = null;
    for (var i = 0; i < sessions.length; i++) {
      if (sessions[i].id === sessionId) {
        session = sessions[i];
        break;
      }
    }
    if (!session) {
      session = {
        id: sessionId,
        title: titleFromPrompt(prompt),
        createdAt: now(),
        updatedAt: now(),
        messages: []
      };
      sessions.unshift(session);
    }
    if (!session.messages.length) {
      session.title = titleFromPrompt(prompt);
      session.createdAt = now();
    }
    var timestamp = now();
    var assistantMsg = { role: "assistant", content: "", ts: timestamp };
    session.messages.push({ role: "user", content: prompt, ts: timestamp }, assistantMsg);
    session.updatedAt = timestamp;
    mockWriteStore(sessions);

    var stopped = false;
    var timers = [];

    function later(fn, delay) {
      var timer = setTimeout(fn, delay);
      timers.push(timer);
      return timer;
    }

    function saveCurrent() {
      session.updatedAt = now();
      // 重新读取并替换，避免覆盖期间产生的其他会话更新。
      var latest = mockReadStore();
      var replaced = false;
      for (var j = 0; j < latest.length; j++) {
        if (latest[j].id === session.id) {
          latest[j] = session;
          replaced = true;
          break;
        }
      }
      if (!replaced) latest.unshift(session);
      latest.sort(function (a, b) {
        return (Number(b.updatedAt) || 0) - (Number(a.updatedAt) || 0);
      });
      mockWriteStore(latest);
    }

    var fullText = reply.content;

    later(function () {
      if (stopped) return;
      if (options.onStatus) options.onStatus("正在检索企业知识库…");
    }, 280);

    later(function () {
      if (stopped) return;
      var position = 0;
      var nextChunk = function () {
        if (stopped) return;
        if (position >= fullText.length) {
          assistantMsg.content = fullText;
          assistantMsg.suggestions = (reply.suggestions || []).slice(0, 4);
          saveCurrent();
          if (options.onDone) options.onDone({ content: fullText, suggestions: assistantMsg.suggestions });
          return;
        }
        var remaining = fullText.length - position;
        var chunkSize = Math.min(remaining, 1 + Math.floor(Math.random() * 4));
        var piece = fullText.slice(position, position + chunkSize);
        position += chunkSize;
        assistantMsg.content += piece;
        if (options.onDelta) options.onDelta(piece);
        if (position >= fullText.length) {
          later(nextChunk, 70);
        } else {
          later(nextChunk, 18 + Math.floor(Math.random() * 26));
        }
      };
      nextChunk();
    }, 620);

    return {
      abort: function () {
        if (stopped) return;
        stopped = true;
        timers.forEach(function (timer) { clearTimeout(timer); });
        timers = [];
        assistantMsg.suggestions = undefined;
        if (!String(assistantMsg.content || "").trim()) {
          session.messages = session.messages.filter(function (item) {
            return item !== assistantMsg;
          });
        } else {
          assistantMsg.stopped = true;
        }
        saveCurrent();
      }
    };
  }

  function buildMockReply(prompt) {
    var text = String(prompt || "").replace(/\s+/g, " ").trim();
    var has = function (keyword) { return text.indexOf(keyword) !== -1; };

    if (has("你好") || has("你是谁") || has("能做什么") || has("能做些什么") || has("推荐几个常用")) {
      return {
        content:
          "你好，我是员工智能助手。你可以把我看作一位熟悉企业内部信息的办公搭档。\n\n**我目前擅长：**\n- 查询制度与流程，例如报销、请假、会议预订\n- 整理工作材料，例如周报、复盘、汇报提纲\n- 快速理解公司动态与市场信息\n\n你可以直接用自然语言提问，也可以点击欢迎页的快捷问题开始体验。",
        suggestions: ["差旅报销需要准备哪些材料？", "帮我写一份本周工作周报"]
      };
    }

    if (has("报销标准") || has("标准是多少") || has("差旅标准")) {
      return {
        content:
          "**差旅费用标准（演示口径）**\n\n- **市内交通**：实报实销，单笔原则上不超过 300 元\n- **高铁 / 动车**：二等座；超过 4 小时可申请一等座\n- **住宿**：一线城市不超过 650 元 / 晚，其他城市不超过 480 元 / 晚\n- **餐补**：出差期间 100 元 / 天\n\n超出标准的部分需要部门负责人特批。以上为演示数据，实际以公司最新制度为准。",
        suggestions: ["发票抬头怎么填？", "在哪里提交报销？"]
      };
    }

    if (has("抬头") || has("发票")) {
      return {
        content:
          "发票抬头请填写公司全称与统一社会信用代码。你可以在 **员工 → 我的 → 账号与服务 → 开票信息** 中一键复制抬头信息。\n\n上传时请注意：电子发票保留 PDF 原件，住宿发票需同时提供消费明细；票据抬头错误会被财务退回。",
        suggestions: ["报销的办理路径是什么？", "报销多久能到账？"]
      };
    }

    if (has("多久能到账") || has("到账")) {
      return {
        content:
          "报销单提交后会依次经过 **部门负责人 → 财务审核 → 出纳付款**。材料齐全的情况下，通常在审批完成后 **3–5 个工作日** 到账。\n\n可在「工作台 → 费用报销 → 我的报销」查看当前节点。演示数据仅供参考。",
        suggestions: ["报销标准是多少？"]
      };
    }

    if (has("报销") || has("差旅") || has("费用")) {
      return {
        content:
          "**差旅报销需要准备这些材料：**\n\n- **出差审批单**：已在「工作台 → 审批中心」提交并通过\n- **交通票据**：高铁票 / 机票行程单与登机牌\n- **住宿发票**：酒店发票及消费明细，抬头为公司全称\n- **拜访记录**：客户拜访纪要或会议签到单\n- **支付凭证**：个人垫付的支付记录\n\n**办理路径**\n工作台 → 费用报销 → 选择「差旅费」→ 关联出差申请 → 上传票据 → 提交部门负责人审批。\n\n建议在费用发生后 30 天内提交；电子发票请上传 PDF 原件。",
        suggestions: ["报销标准是多少？", "发票抬头怎么填？"]
      };
    }

    if (has("请假") || has("年假") || has("休假") || has("审批")) {
      return {
        content:
          "**请假申请流程**\n\n1. 打开「工作台 → 审批中心」，选择对应假期类型\n2. 填写请假时间、事由及工作交接人\n3. 提交后由直属负责人审批，超过 3 天需二级审批\n4. 审批通过后，考勤系统会自动同步\n\n**提醒**：年假建议提前 2 个工作日申请；病假需在返岗后补充相关证明材料。当前演示账号剩余年假为 7.5 天。",
        suggestions: ["请假需要谁审批？", "年假可以跨年吗？"]
      };
    }

    if (has("谁审批")) {
      return {
        content:
          "请假审批人根据请假时长确定：\n\n- **1–3 天**：直属部门负责人审批\n- **超过 3 天**：部门负责人 + 分管领导审批\n- **连续 5 天及以上**：需人力资源部备案\n\n你可以在提交页面看到完整审批链路。",
        suggestions: ["请假申请流程是什么？"]
      };
    }

    if (has("跨年") && has("年假")) {
      return {
        content:
          "年假原则上应在当年度内安排完成。确因工作原因未休完的，经部门负责人与人力资源部确认后，可结转至次年第一季度使用。\n\n具体可联系人力资源部何佳（分机 8405）确认。",
        suggestions: ["请假申请流程是什么？"]
      };
    }

    if (has("周报") || has("总结") || has("复盘") || has("汇报")) {
      if (has("简洁")) {
        return {
          content:
            "**本周工作（精简版）**\n\n1. 完成 3 家重点机构客户回访，形成 2 份需求纪要\n2. 推进客户资产配置方案评审，已完成初稿\n3. 配合部门完成年度经营数据复核\n\n**下周重点**\n- 完成客户方案终稿并提交评审\n- 跟进 2 个待落地项目\n\n把上方内容补充具体数字，即可直接同步给负责人。",
          suggestions: ["如何量化本周成果？"]
        };
      }
      if (has("量化") || has("成果")) {
        return {
          content:
            "量化成果可以从 **数量、效率、质量、客户反馈** 四个维度展开：\n\n- **数量**：完成拜访 / 输出方案 / 协同项目的具体数量\n- **效率**：流程耗时缩短多少、重复工作减少多少\n- **质量**：一次通过率、错误率、返工次数\n- **客户反馈**：满意度、复购或转介绍情况\n\n例如把「拜访了客户」改写为「完成 3 家机构客户回访，达成 2 项后续合作意向」。",
          suggestions: ["帮我写一份本周工作周报", "生成更简洁的版本"]
        };
      }
      return {
        content:
          "当然可以。这里是一份可直接套用的周报框架：\n\n**一、本周完成**\n- 关键任务 1：结果 + 数据\n- 关键任务 2：结果 + 数据\n- 临时协同事项\n\n**二、问题与思考**\n- 遇到的阻碍（一句话说明）\n- 已采取的解决方案\n\n**三、下周计划**\n- 最重要的一件事\n- 需要协同的资源\n- 预计完成时间\n\n如果你告诉我本周做了哪 3 件最重要的事，我可以把这份框架扩写成完整周报。",
        suggestions: ["生成更简洁的版本", "如何量化本周成果？"]
      };
    }

    if (has("上证") || has("指数") || has("大盘") || has("行情") || has("股市")) {
      if (has("点评") || has("解读")) {
        return {
          content:
            "**市场点评（演示）**\n\n12 月 16 日，上证指数收于 3,462.18 点，小幅上涨 0.36%，全天维持震荡偏强格局。成交额较前一交易日温和放大，说明资金风险偏好有所回升。\n\n结构上，高股息与科技成长方向表现相对活跃。短期建议关注成交量能否持续放大，以及权重板块的接力情况。以上内容为固定演示数据，不构成投资建议。",
          suggestions: ["今天有哪些值得关注的方向？"]
        };
      }
      if (has("方向") || has("关注")) {
        return {
          content:
            "结合今日演示行情，可以重点观察三个方向：\n\n- **高股息资产**：在震荡环境中具备防御属性\n- **科技成长**：关注成交活跃度与产业催化\n- **顺周期板块**：留意政策预期与盈利修复节奏\n\n建议结合自身风险承受能力评估，不追涨、不重仓单一方向。演示内容不构成投资建议。",
          suggestions: ["帮我写一段市场点评"]
        };
      }
      return {
        content:
          "**12 月 16 日市场简报（演示数据）**\n\n- **上证指数**：3,462.18 点，上涨 12.47 点，涨幅 **+0.36%**\n- **今开**：3,451.02 点\n- **盘中最高**：3,462.75 点\n- **成交额**：4,286 亿元\n\n整体呈现窄幅震荡、尾盘小幅走强的特征。以上为固定演示数据，不构成任何投资建议。",
        suggestions: ["今天有哪些值得关注的方向？", "帮我写一段市场点评"]
      };
    }

    if (has("新闻") || has("动态") || has("公告") || has("摘要")) {
      return {
        content:
          "**近期公司新闻摘要**\n\n- **12.16**：公司召开 2026 年度工作会议，部署客户服务、数字办公与人才建设等重点任务。\n- **12.15**：员工平台升级，智能问答助手正式上线，支持会话管理与流式回答。\n- **12.12**：第四届员工运动季收官，超过 600 名员工参与。\n- **12.10**：发布年末信息安全防护提示，请及时完成终端安全检查。\n\n想看哪一条的详细内容，可以继续告诉我。新闻内容为固定演示数据。",
        suggestions: ["帮我提炼成三点摘要", "最近有哪些员工活动？"]
      };
    }

    if (has("员工活动") || has("活动")) {
      return {
        content:
          "近期员工活动包括：\n\n- **12月18日 13:30**：2026 年度投资策略会，国际会议中心主会场\n- **12月20日 09:00**：冬日健康跑，滨江绿道东门集合\n- **12月23日 14:00**：AI 办公效率工作坊，16F 创新空间\n\n你可以在 员工「消息」页加入活动提醒。",
        suggestions: ["今天公司有什么新闻？"]
      };
    }

    if (has("会议") || has("会议室") || has("预订")) {
      return {
        content:
          "**会议室预订方式**\n\n1. 打开「工作台 → 会议预订」\n2. 选择日期、时段与参会人数\n3. 系统会展示可用会议室并自动避开冲突\n4. 确认后向参会人发送会议邀请\n\n18F 明德会议室与 20F 清风会议室今天下午仍有余量。演示数据仅供参考。",
        suggestions: ["查看我今天的日程", "如何预订会议室？"]
      };
    }

    if (has("日程") || has("今天安排")) {
      return {
        content:
          "你今天有 3 项日程：\n\n- **10:00** 财富管理部周会 · 18F 明德会议室\n- **14:30** 年度述职沟通 · 20F 清风会议室\n- **16:00** 客户方案线上评审 · 员工会议\n\n最近一项从 16:00 开始，建议提前 10 分钟检查会议材料。",
        suggestions: ["帮我写一份今日工作清单"]
      };
    }

    if (has("清单")) {
      return {
        content:
          "**今日工作清单建议**\n\n- [ ] 09:30 整理客户回访纪要并发送给团队\n- [ ] 11:00 核对 Q4 客户经营数据\n- [ ] 14:20 准备年度述职材料\n- [ ] 15:50 进入客户方案线上评审\n- [ ] 17:30 汇总今日进展，更新周报\n\n完成每项后及时记录关键结论，下班前用 10 分钟复盘。",
        suggestions: ["帮我写一份本周工作周报"]
      };
    }

    return {
      content:
        "我理解你想了解「" +
        titleFromPrompt(text) +
        "」。\n\n这个演示版本内置了制度流程、办公写作和公司资讯等固定知识，当前没有检索到完全匹配的条目。你可以尝试这样问：\n\n- 「差旅报销需要哪些材料？」\n- 「帮我写一份本周工作周报」\n- 「今天上证指数表现如何？」\n- 「公司最近有什么新闻？」\n\n也可以补充更多背景信息，我会把回答组织得更具体。",
      suggestions: ["差旅报销需要准备哪些材料？", "帮我写一份本周工作周报"]
    };
  }

  // ===================== 4. 对外出口（mock / 真实实现按配置切换） =====================

  global.QaApi = {
    config: CONFIG,
    createSession: function () {
      return CONFIG.useMock ? mockCreateSession() : realCreateSession();
    },
    listSessions: function () {
      return CONFIG.useMock ? mockListSessions() : realListSessions();
    },
    getSessionDetail: function (sessionId) {
      return CONFIG.useMock ? mockGetSessionDetail(sessionId) : realGetSessionDetail(sessionId);
    },
    streamChat: function (options) {
      return CONFIG.useMock ? mockStreamChat(options) : realStreamChat(options);
    }
  };
})(window);
