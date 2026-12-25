/**
 * 局域网实时文字对话服务（零构建，单文件）
 * 用法：node chat-server.js [端口]     默认 9095
 * 同局域网内任意设备浏览器打开 http://<本机IP>:9095 即可互发文字，实时到达。
 */
const http = require('http');
const fs = require('fs');
const path = require('path');
const os = require('os');
const { WebSocketServer } = require('ws');

const PORT = Number(process.argv[2] || process.env.PORT || 9095);
const MAX_TEXT = 2000;
const INDEX_FILE = path.join(__dirname, 'index.html');

// ---------------- HTTP：只有一个页面 ----------------
const server = http.createServer((req, res) => {
  if (req.url === '/health') {
    res.writeHead(200, { 'Content-Type': 'application/json; charset=utf-8' });
    res.end(JSON.stringify({ ok: true, online: clients.size }));
    return;
  }
  if (req.url !== '/' && req.url !== '/index.html') {
    res.writeHead(404, { 'Content-Type': 'text/plain; charset=utf-8' });
    res.end('not found');
    return;
  }
  fs.readFile(INDEX_FILE, (err, buf) => {
    if (err) {
      res.writeHead(500, { 'Content-Type': 'text/plain; charset=utf-8' });
      res.end('index.html 读取失败：' + err.message);
      return;
    }
    res.writeHead(200, {
      'Content-Type': 'text/html; charset=utf-8',
      'Cache-Control': 'no-store',
    });
    res.end(buf);
  });
});

// ---------------- WebSocket：广播 ----------------
const wss = new WebSocketServer({ server, path: '/ws' });
const clients = new Map(); // ws -> { id, name, color, joinedAt }
let seq = 0;

const COLORS = ['#2563eb', '#059669', '#d97706', '#7c3aed', '#db2777', '#0891b2', '#dc2626', '#4f46e5'];
const pickColor = () => COLORS[seq % COLORS.length];
const now = () => Date.now();

function send(ws, payload) {
  if (ws.readyState === ws.OPEN) ws.send(JSON.stringify(payload));
}

function broadcast(payload, exceptWs) {
  for (const ws of clients.keys()) {
    if (ws !== exceptWs) send(ws, payload);
  }
}

function memberList() {
  return [...clients.values()].map(c => ({ id: c.id, name: c.name, color: c.color }));
}

function broadcastMembers() {
  broadcast({ type: 'members', members: memberList(), ts: now() });
}

function sysText(text) {
  broadcast({ type: 'system', text, ts: now() });
}

wss.on('connection', (ws, req) => {
  const ip = (req.socket.remoteAddress || '').replace('::ffff:', '');
  const me = { id: 'u' + ++seq, name: '', color: pickColor(), joinedAt: now() };
  clients.set(ws, me);

  send(ws, { type: 'welcome', you: { id: me.id, name: me.name, color: me.color }, ip, ts: now() });

  ws.on('message', (raw) => {
    let msg;
    try {
      msg = JSON.parse(String(raw));
    } catch (e) {
      return;
    }
    if (!msg || typeof msg !== 'object') return;

    if (msg.type === 'join') {
      const old = me.name;
      const name = String(msg.name || '').trim().slice(0, 16) || ('访客' + me.id.slice(1));
      me.name = name;
      send(ws, { type: 'joined', you: { id: me.id, name: me.name, color: me.color } });
      broadcastMembers();
      sysText(old && old !== name ? `${old} 改名为 ${name}` : `${name} 加入了对话（${ip}）`);
      return;
    }

    if (msg.type === 'ping') {
      send(ws, { type: 'pong', ts: now() });
      return;
    }

    if (msg.type === 'typing') {
      broadcast({ type: 'typing', id: me.id, name: me.name, ts: now() }, ws);
      return;
    }

    if (msg.type === 'chat') {
      const text = String(msg.text || '').trim().slice(0, MAX_TEXT);
      if (!text) return;
      broadcast({ type: 'chat', id: me.id, name: me.name || '未命名', color: me.color, text, ts: now() });
    }
  });

  ws.on('close', () => {
    const c = clients.get(ws);
    clients.delete(ws);
    if (c && c.name) {
      broadcastMembers();
      sysText(`${c.name} 离开了对话`);
    }
  });
});

// 心跳：清理半开连接
setInterval(() => {
  for (const ws of clients.keys()) {
    if (ws.isAlive === false) {
      ws.terminate();
      continue;
    }
    ws.isAlive = false;
    try {
      ws.ping();
    } catch (e) { /* ignore */ }
  }
}, 30000);

wss.on('connection', (ws) => {
  ws.isAlive = true;
  ws.on('pong', () => { ws.isAlive = true; });
});

// ---------------- 启动信息：列出局域网地址 ----------------
function lanIPs() {
  const out = [];
  const ifaces = os.networkInterfaces();
  // 跳过虚拟网卡特征，让提示里先出现真正能给同事用的局域网地址
  const VIRTUAL = /vmware|virtualbox|veth|vEthernet|loopback|docker|wsl|tailscale|zerotier|^本地连接\*/i;
  for (const name of Object.keys(ifaces)) {
    for (const it of ifaces[name] || []) {
      if (it.family !== 'IPv4' || it.internal) continue;
      if (it.address.indexOf('169.254.') === 0) continue; // APIPA
      out.push({ name, address: it.address, fake: VIRTUAL.test(name) });
    }
  }
  return out.sort((a, b) => (a.fake - b.fake) || a.name.localeCompare(b.name));
}

server.listen(PORT, '0.0.0.0', () => {
  const ips = lanIPs();
  console.log('局域网文字对话已启动');
  console.log(`  本机访问：http://127.0.0.1:${PORT}`);
  if (ips.length) {
    console.log('  同局域网其他设备访问（优先第一行）：');
    ips.forEach(i => console.log(`    http://${i.address}:${PORT}   ${i.fake ? '(' + i.name + ' · 虚拟网卡)' : '(' + i.name + ')'}`));
  } else {
    console.log('  未检测到局域网 IPv4 地址，请检查网络。');
  }
  console.log(`  健康检查：http://127.0.0.1:${PORT}/health    防火墙需放行 TCP ${PORT}    按 Ctrl+C 停止`);
});
