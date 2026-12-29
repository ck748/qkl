<template>
  <div class="chat-page">
    <!-- 左侧：在线成员与使用说明 -->
    <aside class="chat-side">
      <div class="side-head">
        <div class="mark">💬</div>
        <div>
          <div class="tt">协同对话</div>
          <div class="st">局域网 · WebSocket</div>
        </div>
      </div>

      <div class="sec-title">在线成员 <b>{{ onlineList.length }}</b></div>
      <div class="members">
        <div v-if="!onlineList.length" class="empty-people">还没有其他人在线</div>
        <div v-for="m in onlineList" :key="m.id" class="member">
          <span class="avatar" :style="{ background: m.color }">{{ initial(m.name) }}</span>
          <span class="m-name">{{ m.name || '未命名' }}</span>
          <span class="m-tag" v-if="m.id === me.id">我</span>
          <span class="dot"></span>
        </div>
      </div>

      <div class="side-foot">
        <div class="share-label"><i></i>本页地址（同网段直接打开）</div>
        <div class="share-row">
          <div class="share-url" :title="pageUrl">{{ pageUrl }}</div>
          <button class="mini-btn" @click="copyUrl">{{ copied ? '已复制' : '复制' }}</button>
        </div>
        <div class="tips">
          <kbd>Enter</kbd> 发送 · <kbd>Shift</kbd>+<kbd>Enter</kbd> 换行<br />
          双击气泡可复制该条消息；消息只保存在各自屏幕上，刷新即清空。
        </div>
      </div>
    </aside>

    <!-- 右侧：消息区 -->
    <main class="chat-main">
      <header class="chat-head">
        <div class="ch-left">
          <h2 class="uni-page-title">协同对话</h2>
          <p class="uni-page-subtitle">同一局域网内的电脑、手机打开本页即可实时互发文字</p>
        </div>
        <div class="ch-nick">
          <span class="nick-label">我的昵称</span>
          <input v-model="nickname" maxlength="16" class="nick-input" @change="sendJoin" @keyup.enter="sendJoin" />
        </div>
        <span class="pill" :class="statusClass"><span class="led"></span>{{ statusText }}</span>
      </header>

      <div class="msgs" ref="msgs">
        <div v-if="!list.length" class="hello">
          <div class="big">🚀</div>
          <h3>对话从这里开始</h3>
          <p>发送第一条消息，局域网内其他人会立即收到。</p>
        </div>
        <template v-for="(m, i) in list">
          <div v-if="m.kind === 'system'" :key="'s' + i" class="sys-line">{{ m.text }}</div>
          <div v-else :key="'c' + i" class="msg" :class="{ mine: m.mine, tight: isTight(i) }">
            <span v-if="!m.mine && !isTight(i)" class="avatar" :style="{ background: m.color }">{{ initial(m.name) }}</span>
            <span v-else-if="m.mine" class="avatar" :style="{ background: m.color }">{{ initial(m.name) }}</span>
            <span v-else class="avatar ghost"></span>
            <div class="body">
              <div v-if="!isTight(i)" class="who">
                <span class="nm">{{ m.name }}</span>
                <span class="tm">{{ fmt(m.ts) }}</span>
              </div>
              <div class="bubble" @dblclick="copyText(m.text, $event)">{{ m.text }}</div>
            </div>
          </div>
        </template>
      </div>

      <div class="typing-bar">
        <span v-if="typingNames.length">{{ typingNames.join('、') }} 正在输入<span class="dots"><i></i><i></i><i></i></span></span>
      </div>

      <div class="composer">
        <textarea
          ref="input"
          v-model="draft"
          rows="1"
          maxlength="2000"
          placeholder="输入消息…"
          class="input-shell"
          @input="onInput"
          @keydown.enter.exact.prevent="send"
        ></textarea>
        <div class="meta">
          <span class="count">{{ draft.length }} / 2000</span>
          <button class="send-btn" :disabled="!draft.trim()" @click="send">发送 ➤</button>
        </div>
      </div>
    </main>
  </div>
</template>

<script>
const COLORS = ['#2563eb', '#059669', '#d97706', '#7c3aed', '#db2777', '#0891b2', '#dc2626', '#4f46e5'];
// 依次尝试：devServer 直代理 /ws，其次走 /api 前缀（nginx 只放行 /api 时可用）
const WS_PATHS = ['/ws/chat', '/api/ws/chat'];

const pad = n => String(n).padStart(2, '0');

export default {
  name: 'ChatRoom',
  data() {
    return {
      ws: null,
      wsIndex: 0,
      connected: false,
      retry: 0,
      heartbeat: null,
      reconnectTimer: null,
      me: { id: '', name: '', color: '#2563eb' },
      members: [],
      list: [],
      draft: '',
      typingPeers: {},
      typingTimer: null,
      lastTypingSent: 0,
      copied: false,
      nickname: localStorage.getItem('chatNick') || ''
    };
  },
  computed: {
    onlineList() {
      const arr = this.members.slice();
      if (this.me.id && !arr.some(m => m.id === this.me.id)) {
        arr.unshift({ ...this.me });
      }
      return arr.sort((a, b) => (a.id === this.me.id ? -1 : b.id === this.me.id ? 1 : a.id.localeCompare(b.id)));
    },
    typingNames() {
      const now = Date.now();
      return Object.keys(this.typingPeers)
        .filter(id => this.typingPeers[id].expire > now && id !== this.me.id)
        .map(id => this.typingPeers[id].name || '有人');
    },
    statusText() {
      if (this.connected) return '已连接';
      return this.retry ? '重连中…' : '连接中…';
    },
    statusClass() {
      return this.connected ? 'ok' : 'wait';
    },
    pageUrl() {
      return location.origin + '/chat';
    }
  },
  created() {
    if (!this.nickname) {
      const u = JSON.parse(localStorage.getItem('useradmin') || '{}');
      this.nickname = u.username || u.name || u.realName || '';
    }
    // 兜底昵称，保证首次连接一定会 join，不出现“未命名”
    if (!this.nickname) {
      this.nickname = '访客' + Math.floor(Math.random() * 900 + 100);
      localStorage.setItem('chatNick', this.nickname);
    }
    this.startTypingGC();
    this.connect();
  },
  beforeDestroy() {
    clearInterval(this.heartbeat);
    clearInterval(this.typingTimer);
    clearTimeout(this.reconnectTimer);
    if (this.ws) {
      this.ws.onclose = null;
      this.ws.close();
      this.ws = null;
    }
  },
  methods: {
    initial(name) {
      const s = (name || '?').trim();
      return s ? s.slice(0, 1).toUpperCase() : '?';
    },
    fmt(ts) {
      const d = new Date(ts);
      return pad(d.getHours()) + ':' + pad(d.getMinutes());
    },
    isTight(i) {
      const prev = this.list[i - 1];
      const cur = this.list[i];
      return !!(prev && cur && prev.kind === 'chat' && cur.kind === 'chat' && prev.id === cur.id && cur.ts - prev.ts < 120000);
    },
    // ---------------- 连接 ----------------
    connect() {
      const proto = location.protocol === 'https:' ? 'wss://' : 'ws://';
      const url = proto + location.host + WS_PATHS[this.wsIndex % WS_PATHS.length];
      let sock;
      try {
        sock = new WebSocket(url);
      } catch (e) {
        this.scheduleReconnect();
        return;
      }
      this.ws = sock;
      sock.onopen = () => {
        this.connected = true;
        this.retry = 0;
        this.sendJoin();
        clearInterval(this.heartbeat);
        this.heartbeat = setInterval(() => this.raw({ type: 'ping' }), 25000);
      };
      sock.onmessage = e => this.onMessage(e);
      sock.onerror = () => {
        // 当前路径不通，下次换备选路径
        this.wsIndex++;
      };
      sock.onclose = () => {
        this.connected = false;
        clearInterval(this.heartbeat);
        this.scheduleReconnect();
      };
    },
    scheduleReconnect() {
      this.retry = Math.min(this.retry + 1, 5);
      clearTimeout(this.reconnectTimer);
      this.reconnectTimer = setTimeout(() => this.connect(), Math.min(1000 * this.retry, 6000));
    },
    raw(payload) {
      if (this.ws && this.ws.readyState === WebSocket.OPEN) {
        this.ws.send(JSON.stringify(payload));
        return true;
      }
      return false;
    },
    sendJoin() {
      const name = (this.nickname || '').trim().slice(0, 16);
      if (!name) return;
      localStorage.setItem('chatNick', name);
      this.me.name = name;
      this.raw({ type: 'join', name });
    },
    onMessage(e) {
      let d;
      try {
        d = JSON.parse(e.data);
      } catch (err) {
        return;
      }
      if (d.type === 'welcome' || d.type === 'joined') {
        this.me = { ...this.me, ...d.you };
        if (d.type === 'joined' && this.me.name) {
          localStorage.setItem('chatNick', this.me.name);
        }
      } else if (d.type === 'members') {
        this.members = d.members || [];
      } else if (d.type === 'system') {
        this.list.push({ kind: 'system', text: d.text, ts: d.ts });
        this.scrollBottom();
      } else if (d.type === 'chat') {
        this.list.push({ kind: 'chat', id: d.id, name: d.name, color: d.color, text: d.text, ts: d.ts, mine: d.id === this.me.id });
        if (d.id !== this.me.id) delete this.typingPeers[d.id];
        this.scrollBottom();
      } else if (d.type === 'typing') {
        // 3 秒内没续上就自动消失
        this.typingPeers = { ...this.typingPeers, [d.id]: { name: d.name, expire: Date.now() + 3000 } };
      }
    },
    // ---------------- 输入 ----------------
    // 每秒清理过期的“正在输入”状态，只建一次
    startTypingGC() {
      clearInterval(this.typingTimer);
      this.typingTimer = setInterval(() => {
        const now = Date.now();
        let dirty = false;
        Object.keys(this.typingPeers).forEach(id => {
          if (this.typingPeers[id].expire <= now) {
            delete this.typingPeers[id];
            dirty = true;
          }
        });
        if (dirty) this.typingPeers = { ...this.typingPeers };
      }, 1000);
    },
    onInput() {
      this.autoGrow();
      const now = Date.now();
      if (now - this.lastTypingSent > 1500 && this.draft.length) {
        this.lastTypingSent = now;
        this.raw({ type: 'typing' });
      }
    },
    autoGrow() {
      const el = this.$refs.input;
      if (!el) return;
      el.style.height = 'auto';
      el.style.height = Math.min(el.scrollHeight, 160) + 'px';
    },
    send() {
      const text = this.draft.trim();
      if (!text) return;
      if (!this.raw({ type: 'chat', text })) {
        this.$message.warning('还没连上服务，重连后再按 Enter 发送');
        return;
      }
      this.list.push({ kind: 'chat', id: this.me.id, name: this.me.name || '我', color: this.me.color, text, ts: Date.now(), mine: true });
      this.draft = '';
      this.$nextTick(() => this.autoGrow());
      this.scrollBottom();
    },
    scrollBottom() {
      this.$nextTick(() => {
        const el = this.$refs.msgs;
        if (el) el.scrollTop = el.scrollHeight;
      });
    },
    // ---------------- 复制 ----------------
    copyText(text, ev) {
      const done = () => {
        if (ev && ev.target) {
          const old = ev.target.textContent;
          ev.target.textContent = '已复制 ✓';
          setTimeout(() => { ev.target.textContent = old; }, 900);
        }
      };
      if (navigator.clipboard && navigator.clipboard.writeText) {
        navigator.clipboard.writeText(text).then(done);
      } else {
        window.prompt('复制这段文字：', text);
      }
    },
    copyUrl() {
      this.copyText(this.pageUrl);
      this.copied = true;
      setTimeout(() => { this.copied = false; }, 1400);
    }
  }
};
</script>

<style scoped>
.chat-page {
  display: flex;
  gap: 14px;
  height: calc(100vh - 130px);
  min-height: 0 !important;
  overflow: hidden;
}

/* ---------- 左侧 ---------- */
.chat-side {
  width: 246px;
  flex: none;
  display: flex;
  flex-direction: column;
  background: #ffffff;
  border: 1px solid var(--line, #e2e8f0);
  border-radius: 12px;
  overflow: hidden;
}
.side-head { display: flex; align-items: center; gap: 10px; padding: 14px; border-bottom: 1px solid var(--line, #e2e8f0); }
.side-head .mark {
  width: 34px; height: 34px; border-radius: 9px; flex: none;
  display: grid; place-items: center; font-size: 17px;
  background: linear-gradient(135deg, #2563eb, #7c3aed); color: #fff;
}
.side-head .tt { font-size: 14px; font-weight: 700; color: var(--text, #0f172a); }
.side-head .st { font-size: 11.5px; color: var(--muted, #94a3b8); margin-top: 2px; }

.sec-title { padding: 12px 14px 6px; font-size: 12px; color: var(--muted, #94a3b8); font-weight: 600; }
.sec-title b { color: var(--text, #0f172a); }
.members { flex: 1; min-height: 0; overflow-y: auto; padding: 0 10px 10px; }
.member { display: flex; align-items: center; gap: 8px; padding: 6px 4px; }
.avatar {
  width: 26px; height: 26px; border-radius: 50%; flex: none;
  display: grid; place-items: center; font-size: 12px; font-weight: 700; color: #fff;
}
.avatar.ghost { background: transparent !important; }
.m-name { font-size: 13px; color: var(--text, #0f172a); overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.m-tag { font-size: 11px; color: var(--muted, #94a3b8); }
.dot { width: 7px; height: 7px; border-radius: 50%; background: #059669; margin-left: auto; flex: none; box-shadow: 0 0 0 3px rgba(5, 150, 105, .14); }
.empty-people { padding: 16px 8px; color: var(--muted, #94a3b8); font-size: 12.5px; text-align: center; line-height: 1.8; }

.side-foot { border-top: 1px solid var(--line, #e2e8f0); padding: 12px 14px 14px; }
.share-label { font-size: 11px; color: var(--muted, #94a3b8); margin-bottom: 6px; display: flex; align-items: center; gap: 6px; }
.share-label i { width: 6px; height: 6px; border-radius: 50%; background: #2563eb; }
.share-row { display: flex; align-items: center; gap: 8px; }
.share-url {
  flex: 1; min-width: 0;
  font-family: ui-monospace, Consolas, monospace; font-size: 11.5px; color: var(--sub, #475569);
  background: #f8fafc; border: 1px solid var(--line, #e2e8f0); border-radius: 8px;
  padding: 7px 9px; overflow: hidden; text-overflow: ellipsis; white-space: nowrap;
}
.mini-btn {
  height: 30px; padding: 0 11px; font-size: 12px; font-weight: 600; cursor: pointer; flex: none;
  color: #2563eb; background: #eff6ff; border: 1px solid #dbeafe; border-radius: 8px;
}
.mini-btn:hover { background: #dbeafe; }
.tips { margin-top: 12px; color: var(--muted, #94a3b8); font-size: 11.5px; line-height: 1.85; }
.tips kbd {
  font-family: inherit; font-size: 11px; color: var(--sub, #475569);
  background: #f1f5f9; border: 1px solid var(--line, #e2e8f0); border-bottom-width: 2px; border-radius: 5px; padding: 1px 5px;
}

/* ---------- 右侧 ---------- */
.chat-main {
  flex: 1; min-width: 0;
  display: flex; flex-direction: column;
  background: #ffffff; border: 1px solid var(--line, #e2e8f0); border-radius: 12px; overflow: hidden;
}
.chat-head {
  flex: none; display: flex; align-items: center; gap: 14px;
  padding: 14px 18px; border-bottom: 1px solid var(--line, #e2e8f0);
}
.ch-left { min-width: 0; }
.chat-head h2 { font-size: 16px; margin: 0; color: var(--text, #0f172a); }
.chat-head .uni-page-subtitle { margin: 3px 0 0; font-size: 12px; color: var(--muted, #94a3b8); }
.ch-nick { margin-left: auto; display: flex; align-items: center; gap: 8px; flex: none; }
.nick-label { font-size: 12px; color: var(--muted, #94a3b8); }
.nick-input {
  width: 130px; height: 32px; padding: 0 10px; font-size: 13px;
  color: var(--text, #0f172a); background: #f8fafc;
  border: 1px solid var(--line, #e2e8f0); border-radius: 8px; outline: none;
}
.nick-input:focus { border-color: #2563eb; background: #fff; }

.pill { display: inline-flex; align-items: center; gap: 6px; flex: none; font-size: 12px; padding: 5px 11px; border-radius: 999px; }
.pill.ok { color: #047857; background: #ecfdf5; border: 1px solid #a7f3d0; }
.pill.wait { color: #b45309; background: #fffbeb; border: 1px solid #fde68a; }
.pill .led { width: 7px; height: 7px; border-radius: 50%; background: currentColor; }
.pill.ok .led { animation: blink 1.8s infinite; }
@keyframes blink { 0%, 100% { opacity: 1; } 50% { opacity: .35; } }

.msgs { flex: 1; min-height: 0; overflow-y: auto; padding: 16px 18px; }
.hello { text-align: center; color: var(--muted, #94a3b8); padding: 60px 20px; }
.hello .big { font-size: 40px; }
.hello h3 { margin: 10px 0 6px; color: var(--text, #0f172a); font-size: 16px; }
.hello p { margin: 0; font-size: 13px; line-height: 1.8; }

.sys-line { text-align: center; font-size: 11.5px; color: var(--muted, #94a3b8); margin: 10px 0; }

.msg { display: flex; gap: 10px; margin-bottom: 12px; }
.msg.tight { margin-bottom: 4px; }
.msg.mine { flex-direction: row-reverse; }
.msg .body { max-width: 72%; min-width: 0; }
.msg.mine .body { display: flex; flex-direction: column; align-items: flex-end; }
.who { display: flex; align-items: baseline; gap: 8px; margin-bottom: 4px; }
.who .nm { font-size: 12px; font-weight: 600; color: var(--sub, #475569); }
.who .tm { font-size: 11px; color: var(--muted, #94a3b8); }
.bubble {
  font-size: 13.5px; line-height: 1.7; word-break: break-word; white-space: pre-wrap;
  padding: 9px 13px; border-radius: 12px; background: #f1f5f9; color: var(--text, #0f172a);
  border: 1px solid var(--line, #e2e8f0);
}
.msg.mine .bubble {
  background: linear-gradient(135deg, #2563eb, #4f46e5); color: #fff; border-color: transparent;
}

.typing-bar { flex: none; min-height: 20px; padding: 0 18px; font-size: 12px; color: var(--muted, #94a3b8); }
.dots i { display: inline-block; width: 3px; height: 3px; margin-left: 3px; border-radius: 50%; background: #94a3b8; animation: jump 1.2s infinite; }
.dots i:nth-child(2) { animation-delay: .2s; }
.dots i:nth-child(3) { animation-delay: .4s; }
@keyframes jump { 0%, 60%, 100% { transform: translateY(0); opacity: .5; } 30% { transform: translateY(-3px); opacity: 1; } }

.composer { flex: none; border-top: 1px solid var(--line, #e2e8f0); padding: 12px 18px 14px; }
.input-shell {
  width: 100%; box-sizing: border-box; min-height: 46px; max-height: 160px; resize: none;
  padding: 12px 14px; font-size: 13.5px; line-height: 1.7; font-family: inherit;
  color: var(--text, #0f172a); background: #f8fafc;
  border: 1px solid var(--line, #e2e8f0); border-radius: 10px; outline: none;
}
.input-shell:focus { border-color: #2563eb; background: #fff; }
.meta { display: flex; align-items: center; margin-top: 8px; }
.count { font-size: 11.5px; color: var(--muted, #94a3b8); }
.send-btn {
  margin-left: auto; height: 36px; padding: 0 20px; font-size: 13.5px; font-weight: 600; cursor: pointer;
  color: #fff; background: linear-gradient(135deg, #2563eb, #4f46e5); border: none; border-radius: 9px;
}
.send-btn:disabled { opacity: .5; cursor: not-allowed; }

@media (max-width: 1100px) {
  .chat-side { width: 200px; }
  .msg .body { max-width: 80%; }
}
@media (max-width: 860px) {
  .chat-page { flex-direction: column; height: calc(100vh - 150px); }
  .chat-side { width: 100%; max-height: 180px; }
  .ch-nick { display: none; }
}
</style>
