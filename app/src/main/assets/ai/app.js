(() => {
  "use strict";

  // Huawei devices without Google services may still ship Chrome 83 WebView,
  // which does not apply flexbox gap. The extra class enables margin fallbacks.
  const chromeVersion = navigator.userAgent.match(/Chrome\/(\d+)/i);
  if (chromeVersion && Number(chromeVersion[1]) < 84) {
    document.documentElement.classList.add("legacy-flex-gap");
  }

  const MAX_INPUT_HEIGHT = 100;
  // 服务端接口统一封装在 api.js 的 QaApi 中，这里只负责界面与交互。
  const api = window.QaApi;

  const els = {
    app: document.getElementById("app"),
    backBtn: document.getElementById("backBtn"),
    newChatBtn: document.getElementById("newChatBtn"),
    menuBtn: document.getElementById("menuBtn"),
    historyDot: document.getElementById("historyDot"),
    welcomeHistoryBtn: document.getElementById("welcomeHistoryBtn"),
    welcomeHistoryCount: document.getElementById("welcomeHistoryCount"),
    welcome: document.getElementById("welcome"),
    suggestionGrid: document.getElementById("suggestionGrid"),
    chatScroll: document.getElementById("chatScroll"),
    messages: document.getElementById("messages"),
    input: document.getElementById("messageInput"),
    sendBtn: document.getElementById("sendBtn"),
    composer: document.getElementById("composer"),
    drawerRoot: document.getElementById("drawerRoot"),
    drawerBackdrop: document.getElementById("drawerBackdrop"),
    drawerCloseBtn: document.getElementById("drawerCloseBtn"),
    sessionList: document.getElementById("sessionList"),
    historyCount: document.getElementById("historyCount"),
    toast: document.getElementById("toast")
  };

  const BASE_TITLE = document.title;

  const state = {
    sessions: [],
    current: createBlankSession(),
    streaming: false,
    streamHandle: null,
    streamingMessage: null,
    openingSession: false,
    drawerOpen: false,
    toastTimer: null
  };

  function now() {
    return Date.now();
  }

  function createBlankSession() {
    return {
      id: "",
      title: "新会话",
      createdAt: 0,
      updatedAt: 0,
      messages: []
    };
  }

  function escapeHtml(value) {
    return String(value)
      .replace(/&/g, "&amp;")
      .replace(/</g, "&lt;")
      .replace(/>/g, "&gt;")
      .replace(/"/g, "&quot;")
      .replace(/'/g, "&#39;");
  }

  function twoDigits(num) {
    return String(num).padStart(2, "0");
  }

  function formatClock(timestamp) {
    if (!timestamp) return "";
    const d = new Date(timestamp);
    return `${twoDigits(d.getHours())}:${twoDigits(d.getMinutes())}`;
  }

  function isSameDay(a, b) {
    return (
      a.getFullYear() === b.getFullYear() &&
      a.getMonth() === b.getMonth() &&
      a.getDate() === b.getDate()
    );
  }

  function formatSessionDate(timestamp) {
    if (!timestamp) return "刚刚";
    const date = new Date(timestamp);
    const today = new Date();
    if (isSameDay(date, today)) {
      return `今天 ${formatClock(timestamp)}`;
    }
    const yesterday = new Date();
    yesterday.setDate(today.getDate() - 1);
    if (isSameDay(date, yesterday)) {
      return `昨天 ${formatClock(timestamp)}`;
    }
    if (date.getFullYear() === today.getFullYear()) {
      return `${date.getMonth() + 1}月${date.getDate()}日 ${formatClock(timestamp)}`;
    }
    return `${date.getFullYear()}年${date.getMonth() + 1}月${date.getDate()}日`;
  }

  function formatRelative(timestamp) {
    if (!timestamp) return "刚刚";
    const diff = Math.max(0, now() - timestamp);
    const minute = 60 * 1000;
    const hour = 60 * minute;
    const day = 24 * hour;
    if (diff < minute) return "刚刚";
    if (diff < hour) return `${Math.floor(diff / minute)} 分钟前`;
    if (diff < day) return `${Math.floor(diff / hour)} 小时前`;
    const date = new Date(timestamp);
    const today = new Date();
    if (isSameDay(date, today)) return "今天";
    const yesterday = new Date();
    yesterday.setDate(today.getDate() - 1);
    if (isSameDay(date, yesterday)) return "昨天";
    return `${date.getMonth() + 1}月${date.getDate()}日`;
  }

  function titleFromPrompt(prompt) {
    const clean = prompt.replace(/\s+/g, " ").trim();
    if (clean.length <= 18) return clean;
    return `${clean.slice(0, 18)}…`;
  }

  function renderMarkdown(raw) {
    const source = escapeHtml(raw || "");
    const lines = source.split("\n");
    const html = [];
    let listType = null;

    const closeList = () => {
      if (listType) {
        html.push(`</${listType}>`);
        listType = null;
      }
    };

    const inline = (text) =>
      text
        .replace(/\*\*(.+?)\*\*/g, "<strong>$1</strong>")
        .replace(/`([^`]+)`/g, "<code>$1</code>");

    for (const originalLine of lines) {
      const line = originalLine.trim();
      if (!line) {
        closeList();
        html.push('<span class="lead-space"></span>');
        continue;
      }

      if (/^####\s+/.test(line)) {
        closeList();
        html.push(`<h4>${inline(line.replace(/^####\s+/, ""))}</h4>`);
        continue;
      }
      if (/^###\s+/.test(line)) {
        closeList();
        html.push(`<h4>${inline(line.replace(/^###\s+/, ""))}</h4>`);
        continue;
      }
      if (line === "---") {
        closeList();
        html.push("<hr />");
        continue;
      }
      if (/^[-•]\s+/.test(line)) {
        if (listType !== "ul") {
          closeList();
          html.push("<ul>");
          listType = "ul";
        }
        html.push(`<li>${inline(line.replace(/^[-•]\s+/, ""))}</li>`);
        continue;
      }
      if (/^\d+[.、]\s+/.test(line)) {
        if (listType !== "ol") {
          closeList();
          html.push("<ol>");
          listType = "ol";
        }
        html.push(`<li>${inline(line.replace(/^\d+[.、]\s+/, ""))}</li>`);
        continue;
      }
      closeList();
      html.push(`<p>${inline(line)}</p>`);
    }
    closeList();
    return html.join("");
  }

  function messageHtml(message, index) {
    if (message.role === "user") {
      return `
        <div class="msg user">
          <div class="user-bubble">${escapeHtml(message.content)}</div>
        </div>
      `;
    }

    const isStreaming = message.streaming === true;
    const hasText = String(message.content || "").trim().length > 0;
    let bubbleContent;

    if (isStreaming && !hasText) {
      bubbleContent = `
        <div class="typing" aria-label="正在生成回答">
          <span></span><span></span><span></span>
          <span class="typing-label" data-thinking-label>${escapeHtml(message.statusLabel || "正在理解你的问题…")}</span>
        </div>
      `;
    } else {
      bubbleContent = `<div class="md">${renderMarkdown(message.content)}</div>`;
      if (isStreaming) bubbleContent += '<span class="cursor" aria-hidden="true"></span>';
    }

    const stoppedLabel = message.stopped ? " · 已停止" : "";
    const meta = `<div class="assistant-meta"><strong>员工智能助手</strong><span>·</span><span>${formatClock(message.ts)}${stoppedLabel}</span></div>`;
    const copyButton = !isStreaming && hasText
      ? `
        <div class="msg-tools">
          <button class="copy-btn" type="button" data-copy-index="${index}" aria-label="复制回答">
            <svg viewBox="0 0 24 24" aria-hidden="true"><rect x="8" y="8" width="11" height="12" rx="2"/><path d="M16 8V6a2 2 0 0 0-2-2H6a2 2 0 0 0-2 2v9a2 2 0 0 0 2 2h2"/></svg>
            复制
          </button>
        </div>
      `
      : "";

    const followups = !isStreaming && Array.isArray(message.suggestions) && message.suggestions.length
      ? `
        <div class="followups">
          ${message.suggestions
            .map(
              (suggestion) =>
                `<button class="followup-btn" type="button" data-followup="${escapeHtml(suggestion)}">${escapeHtml(suggestion)}</button>`
            )
            .join("")}
        </div>
      `
      : "";

    return `
      <div class="msg assistant">
        <div class="assistant-avatar" aria-hidden="true">
          <svg viewBox="0 0 24 24"><path d="M12 2.8l1.9 5.5a3.6 3.6 0 0 0 2.1 2.1l5.5 1.9-5.5 1.9a3.6 3.6 0 0 0-2.1 2.1L12 21.8l-1.9-5.5a3.6 3.6 0 0 0-2.1-2.1l-5.5-1.9 5.5-1.9a3.6 3.6 0 0 0 2.1-2.1L12 2.8z"/></svg>
        </div>
        <div class="assistant-body">
          ${meta}
          <div class="assistant-bubble" data-streaming="${isStreaming}">${bubbleContent}</div>
          ${copyButton}
          ${followups}
        </div>
      </div>
    `;
  }

  function renderChat() {
    document.title = state.current.messages.length > 0 && state.current.title
      ? state.current.title + " - " + BASE_TITLE
      : BASE_TITLE;
    const hasMessages = state.current.messages.length > 0;
    els.welcome.style.display = hasMessages ? "none" : "";
    els.messages.innerHTML = "";

    if (!hasMessages) {
      updateHistoryBadge();
      return;
    }

    const pieces = [
      `<div class="conversation-start">${formatSessionDate(state.current.createdAt)}</div>`
    ];
    state.current.messages.forEach((message, index) => {
      pieces.push(messageHtml(message, index));
    });
    els.messages.innerHTML = pieces.join("");
    updateHistoryBadge();
  }

  function updateHistoryBadge() {
    const count = state.sessions.length;
    els.historyDot.classList.toggle("show", count > 0);
    els.welcomeHistoryCount.textContent = String(count);
    els.historyCount.textContent = String(count);
  }

  function renderHistory() {
    const sorted = [...state.sessions].sort((a, b) => b.updatedAt - a.updatedAt);
    updateHistoryBadge();

    if (!sorted.length) {
      els.sessionList.innerHTML = `
        <div class="session-empty">
          <div class="session-empty-icon">
            <svg viewBox="0 0 24 24"><path d="M4 5.5h16v12H9l-5 4v-16z"/><path d="M8 9.5h8M8 14h5"/></svg>
          </div>
          <h3>还没有会话记录</h3>
          <p>开始一次新的对话，<br>它会自动保存在这里。</p>
        </div>
      `;
      return;
    }

    const items = sorted
      .map((session) => {
        const isCurrent = session.id === state.current.id && state.current.messages.length > 0;
        const turns = Math.max(1, Number(session.turns) || 1);
        return `
          <div class="session-item${isCurrent ? " active" : ""}" data-session-id="${escapeHtml(session.id)}" role="button" tabindex="0" aria-label="打开会话：${escapeHtml(session.title)}">
            <div class="session-icon" aria-hidden="true">
              <svg viewBox="0 0 24 24"><path d="M4 5.5h16v12H9l-5 4v-16z"/><path d="M8 9.5h8M8 14h5"/></svg>
            </div>
            <div class="session-content">
              <div class="session-topline">
                <span class="session-title">${escapeHtml(session.title)}</span>
                ${isCurrent ? '<span class="session-current">当前</span>' : ""}
              </div>
              <div class="session-preview">${escapeHtml(session.preview || "暂无对话内容")}</div>
              <div class="session-meta">
                <span>${formatRelative(session.updatedAt)}</span>
                <span class="meta-dot"></span>
                <span>${turns} 轮对话</span>
              </div>
            </div>
          </div>
        `;
      })
      .join("");

    els.sessionList.innerHTML = items;
  }

  function refreshSessions() {
    return api
      .listSessions()
      .then((list) => {
        state.sessions = Array.isArray(list) ? list : [];
        updateHistoryBadge();
        if (state.drawerOpen) renderHistory();
      })
      .catch(() => {
        // 列表查询失败时保留上一次结果，不打断当前对话。
      });
  }

  function scrollToBottom(force) {
    requestAnimationFrame(() => {
      const distance =
        els.chatScroll.scrollHeight -
        els.chatScroll.scrollTop -
        els.chatScroll.clientHeight;
      if (force || distance < 120) {
        els.chatScroll.scrollTop = els.chatScroll.scrollHeight + 20;
      }
    });
  }

  function isNearBottom() {
    return (
      els.chatScroll.scrollHeight -
        els.chatScroll.scrollTop -
        els.chatScroll.clientHeight <
      120
    );
  }

  function setComposerStreaming(streaming) {
    els.sendBtn.classList.toggle("streaming", streaming);
    els.sendBtn.setAttribute("aria-label", streaming ? "停止生成" : "发送消息");
    updateSendState();
  }

  function updateSendState() {
    const hasInput = els.input.value.trim().length > 0;
    els.sendBtn.disabled = state.streaming ? false : !hasInput;
    els.sendBtn.setAttribute(
      "aria-label",
      state.streaming ? "停止生成" : hasInput ? "发送消息" : "请输入问题后发送"
    );
  }

  function autoResizeInput() {
    els.input.style.height = "auto";
    els.input.style.height = `${Math.min(els.input.scrollHeight, MAX_INPUT_HEIGHT)}px`;
  }

  function showToast(message) {
    clearTimeout(state.toastTimer);
    els.toast.textContent = message;
    els.toast.classList.add("show");
    state.toastTimer = setTimeout(() => {
      els.toast.classList.remove("show");
    }, 1900);
  }

  function updateStreamingBubble(messageRef) {
    const bubble = els.messages.querySelector('.assistant-bubble[data-streaming="true"]');
    if (!bubble) return;
    if (!messageRef.content) {
      bubble.innerHTML = `
        <div class="typing" aria-label="正在生成回答">
          <span></span><span></span><span></span>
          <span class="typing-label">${escapeHtml(messageRef.statusLabel || "正在理解你的问题…")}</span>
        </div>
      `;
      return;
    }
    // Hide still-unpaired markdown emphasis markers while the answer is arriving.
    let streamingText = messageRef.content.replace(/\*/g, "");
    // Avoid flashing an empty bullet/number while a list item is still being typed.
    streamingText = streamingText.replace(/\n(?:\d+[.、]?|[-•])\s*$/, "");
    bubble.innerHTML =
      `<div class="md">${renderMarkdown(streamingText)}</div><span class="cursor" aria-hidden="true"></span>`;
  }

  function setThinkingLabel(label) {
    const message = state.streamingMessage;
    if (message) message.statusLabel = label;
    const labelEl = els.messages.querySelector("[data-thinking-label]");
    if (labelEl) labelEl.textContent = label;
  }

  function sendMessage(rawPrompt) {
    if (state.streaming) return;
    const prompt = String(rawPrompt || "").trim();
    if (!prompt) {
      showToast("先输入一个问题吧");
      return;
    }

    const ensureSession = state.current.id
      ? Promise.resolve(state.current)
      : api.createSession().then((session) => {
          state.current = {
            id: session.id,
            title: session.title || "新会话",
            createdAt: session.createdAt || now(),
            updatedAt: session.updatedAt || now(),
            messages: state.current.messages
          };
          return state.current;
        });

    const timestamp = now();
    if (state.current.messages.length === 0) {
      state.current.title = titleFromPrompt(prompt);
      state.current.createdAt = timestamp;
    }
    state.current.updatedAt = timestamp;
    state.current.messages.push({
      role: "user",
      content: prompt,
      ts: timestamp
    });
    const placeholder = {
      role: "assistant",
      content: "",
      ts: timestamp,
      streaming: true,
      statusLabel: "正在理解你的问题…"
    };
    state.current.messages.push(placeholder);
    state.streaming = true;
    state.streamingMessage = placeholder;

    els.input.value = "";
    autoResizeInput();
    renderChat();
    setComposerStreaming(true);
    scrollToBottom(true);
    els.input.blur();

    ensureSession
      .then((session) => {
        if (!state.streaming || state.streamingMessage !== placeholder) return;
        startStream(session.id, prompt, placeholder);
      })
      .catch(() => {
        if (state.streamingMessage !== placeholder) return;
        finishWithError(placeholder, "创建会话失败，请稍后重试");
      });
  }

  function startStream(sessionId, prompt, placeholder) {
    let handle = null;
    handle = api.streamChat({
      sessionId: sessionId,
      prompt: prompt,
      onStatus: (label) => {
        if (state.streamingMessage !== placeholder) return;
        setThinkingLabel(label);
      },
      onDelta: (piece) => {
        if (state.streamingMessage !== placeholder) return;
        const stickToBottom = isNearBottom();
        placeholder.content += piece;
        updateStreamingBubble(placeholder);
        if (stickToBottom) scrollToBottom(false);
      },
      onDone: (result) => {
        if (state.streamingMessage !== placeholder) return;
        state.streaming = false;
        state.streamHandle = null;
        state.streamingMessage = null;
        placeholder.content = result && result.content !== undefined ? result.content : placeholder.content;
        placeholder.streaming = false;
        placeholder.stopped = false;
        placeholder.suggestions = result && Array.isArray(result.suggestions) ? result.suggestions : [];
        delete placeholder.statusLabel;
        state.current.updatedAt = now();
        setComposerStreaming(false);
        renderChat();
        scrollToBottom(true);
        refreshSessions();
      },
      onError: (error) => {
        if (state.streamingMessage !== placeholder) return;
        finishWithError(placeholder, "回答生成失败，请稍后重试");
      }
    });
    if (state.streamingMessage === placeholder) {
      state.streamHandle = handle;
    }
  }

  function finishWithError(placeholder, message) {
    state.streaming = false;
    state.streamHandle = null;
    state.streamingMessage = null;
    placeholder.streaming = false;
    placeholder.stopped = true;
    if (!String(placeholder.content || "").trim()) {
      placeholder.content = message;
    }
    delete placeholder.statusLabel;
    setComposerStreaming(false);
    renderChat();
    scrollToBottom(true);
    showToast(message);
    refreshSessions();
  }

  function stopStreaming(options = {}) {
    if (!state.streaming) return;
    const handle = state.streamHandle;
    state.streaming = false;
    state.streamHandle = null;
    state.streamingMessage = null;
    if (handle && typeof handle.abort === "function") {
      try {
        handle.abort();
      } catch (error) {
        // Ignore abort failures.
      }
    }
    const message = state.current.messages[state.current.messages.length - 1];
    if (message && message.role === "assistant" && message.streaming) {
      message.streaming = false;
      message.suggestions = [];
      delete message.statusLabel;
      if (!String(message.content || "").trim()) {
        state.current.messages = state.current.messages.filter((item) => item !== message);
      } else {
        message.stopped = true;
      }
    }
    state.current.updatedAt = now();
    setComposerStreaming(false);
    renderChat();
    refreshSessions();
    if (!options.silent) showToast("已停止生成");
    updateSendState();
  }

  function startNewChat(options = {}) {
    if (state.streaming) stopStreaming({ silent: true });
    els.input.value = "";
    autoResizeInput();
    state.current = createBlankSession();
    state.streamingMessage = null;
    setComposerStreaming(false);
    renderChat();
    closeDrawer();
    api.createSession()
      .then((session) => {
        // 仅当用户没有立即开始新对话时，才采用服务端返回的新会话。
        if (!state.current.id && state.current.messages.length === 0) {
          state.current.id = session.id;
          state.current.title = session.title || "新会话";
          state.current.createdAt = session.createdAt || now();
          state.current.updatedAt = session.updatedAt || now();
        }
        refreshSessions();
      })
      .catch(() => {
        refreshSessions();
      });
    if (!options.silent) showToast("已新建会话");
  }

  function openSession(sessionId) {
    if (state.streaming) stopStreaming({ silent: true });
    if (state.openingSession) return;
    state.openingSession = true;
    api.getSessionDetail(sessionId)
      .then((detail) => {
        state.current = {
          id: detail.id || sessionId,
          title: detail.title || "历史会话",
          createdAt: detail.createdAt || now(),
          updatedAt: detail.updatedAt || now(),
          messages: (detail.messages || []).map((message) => ({
            role: message.role,
            content: message.content,
            ts: message.ts,
            suggestions: message.suggestions ? message.suggestions.slice() : undefined
          }))
        };
        closeDrawer();
        renderChat();
        renderHistory();
        setTimeout(() => scrollToBottom(true), 30);
      })
      .catch(() => {
        showToast("会话详情加载失败");
      })
      .then(() => {
        state.openingSession = false;
      });
  }

  function openDrawer() {
    renderHistory();
    state.drawerOpen = true;
    els.drawerRoot.classList.add("open");
    els.drawerRoot.setAttribute("aria-hidden", "false");
    els.menuBtn.setAttribute("aria-expanded", "true");
    refreshSessions();
  }

  function closeDrawer() {
    state.drawerOpen = false;
    els.drawerRoot.classList.remove("open");
    els.drawerRoot.setAttribute("aria-hidden", "true");
    els.menuBtn.setAttribute("aria-expanded", "false");
  }

  function closePage() {
    try {
      if (window.AndroidBridge && typeof window.AndroidBridge.close === "function") {
        window.AndroidBridge.close();
        return;
      }
    } catch (error) {
      // Running in a regular browser preview.
    }
    if (window.history.length > 1) {
      window.history.back();
    } else {
      showToast("当前为浏览器预览模式");
    }
  }

  function copyAssistantMessage(index) {
    const message = state.current.messages[index];
    if (!message || message.role !== "assistant") return;
    const text = String(message.content || "").trim();
    if (!text) return;

    const fallbackCopy = () => {
      const helper = document.createElement("textarea");
      helper.value = text;
      helper.setAttribute("readonly", "");
      helper.style.position = "fixed";
      helper.style.left = "-9999px";
      document.body.appendChild(helper);
      helper.select();
      let succeeded = false;
      try {
        succeeded = document.execCommand("copy");
      } catch (error) {
        succeeded = false;
      }
      document.body.removeChild(helper);
      showToast(succeeded ? "回答已复制" : "复制失败，请长按选择文本");
    };

    if (navigator.clipboard && navigator.clipboard.writeText) {
      navigator.clipboard
        .writeText(text)
        .then(() => showToast("回答已复制"))
        .catch(fallbackCopy);
    } else {
      fallbackCopy();
    }
  }

  // Event bindings
  els.backBtn.addEventListener("click", closePage);

  els.menuBtn.addEventListener("click", openDrawer);
  els.welcomeHistoryBtn.addEventListener("click", openDrawer);
  els.drawerCloseBtn.addEventListener("click", closeDrawer);
  els.drawerBackdrop.addEventListener("click", closeDrawer);

  els.newChatBtn.addEventListener("click", () => startNewChat());

  els.input.addEventListener("input", () => {
    autoResizeInput();
    updateSendState();
  });

  els.input.addEventListener("keydown", (event) => {
    if (event.key !== "Enter" || event.shiftKey || event.isComposing) return;
    event.preventDefault();
    if (state.streaming) return;
    if (els.input.value.trim()) {
      sendMessage(els.input.value);
    }
  });

  els.input.addEventListener("focus", () => {
    setTimeout(() => scrollToBottom(false), 260);
  });

  els.sendBtn.addEventListener("click", () => {
    if (state.streaming) {
      stopStreaming();
      return;
    }
    sendMessage(els.input.value);
  });

  els.suggestionGrid.addEventListener("click", (event) => {
    const card = event.target.closest(".suggestion-card");
    if (!card) return;
    if (state.streaming) return;
    sendMessage(card.dataset.prompt || card.textContent);
  });

  els.messages.addEventListener("click", (event) => {
    const copyButton = event.target.closest(".copy-btn");
    if (copyButton) {
      copyAssistantMessage(Number(copyButton.dataset.copyIndex));
      return;
    }
    const followup = event.target.closest(".followup-btn");
    if (followup) {
      if (!state.streaming) {
        sendMessage(followup.dataset.followup || followup.textContent);
      }
    }
  });

  els.sessionList.addEventListener("click", (event) => {
    const item = event.target.closest(".session-item");
    if (item) openSession(item.dataset.sessionId);
  });

  els.sessionList.addEventListener("keydown", (event) => {
    if (event.key !== "Enter" && event.key !== " ") return;
    const item = event.target.closest(".session-item");
    if (!item) return;
    event.preventDefault();
    openSession(item.dataset.sessionId);
  });

  document.addEventListener("keydown", (event) => {
    if (event.key === "Escape" && state.drawerOpen) {
      closeDrawer();
    }
  });

  window.addEventListener("pagehide", () => {
    if (state.streaming) {
      stopStreaming({ silent: true });
    }
  });

  window.AiApp = {
    handleAndroidBack() {
      if (state.drawerOpen) {
        closeDrawer();
        return true;
      }
      return false;
    }
  };

  // Boot：先通过新建会话接口拿到会话 ID，再拉取历史列表。
  renderChat();
  updateSendState();
  autoResizeInput();
  refreshSessions();
  api.createSession()
    .then((session) => {
      if (!state.current.id && state.current.messages.length === 0) {
        state.current.id = session.id;
        state.current.title = session.title || "新会话";
        state.current.createdAt = session.createdAt || now();
        state.current.updatedAt = session.updatedAt || now();
      }
    })
    .catch(() => {
      // 新建会话失败时不阻塞页面，用户发送消息时会再次尝试。
    });
})();
