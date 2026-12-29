/**
 * 实时文字对话服务（零构建，单文件）
 * 用法：node chat-server.js [端口]     默认 9095
 * 同一局域网：任意设备浏览器打开 http://<本机IP>:9095 即可互发文字，实时到达。
 * 不在同一网络：两端装上 Tailscale 加入同一 tailnet，打开 http://<100.x 地址>:9095 同样能连。
 * 附带接口：/health 在线人数    /info 可用地址列表
 */
const http = require('http');
const fs = require('fs');
const path = require('path');
const os = require('os');
const { WebSocketServer } = require('ws');

const PORT = Number(process.argv[2] || process.env.PORT || 9095);
const MAX_TEXT = 2000;
const INDEX_FILE = path.join(__dirname, 'index.html');

const MIME = {
  '.html': 'text/html; charset=utf-8',
  '.js': 'text/javascript; charset=utf-8',
  '.css': 'text/css; charset=utf-8',
  '.jpg': 'image/jpeg',
  '.jpeg': 'image/jpeg',
  '.png': 'image/png',
  '.svg': 'image/svg+xml',
  '.ico': 'image/x-icon',
};

// ---------------- HTTP：页面 + 静态资源 ----------------
const server = http.createServer((req, res) => {
  const url = decodeURIComponent((req.url || '/').split('?')[0]);

  if (url === '/health') {
    res.writeHead(200, { 'Content-Type': 'application/json; charset=utf-8' });
    res.end(JSON.stringify({ ok: true, online: clients.size }));
    return;
  }

  // 供页面查询可用地址：局域网地址 + 异地（Tailscale）地址
  if (url === '/info') {
    const ips = lanIPs();
    const fmt = (list) => list.map(i => `http://${i.address}:${PORT}`);
    res.writeHead(200, { 'Content-Type': 'application/json; charset=utf-8' });
    res.end(JSON.stringify({
      ok: true,
      port: PORT,
      lan: fmt(ips.filter(i => !i.ts && !i.fake)),
      remote: fmt(ips.filter(i => i.ts)),
      virtual: fmt(ips.filter(i => !i.ts && i.fake)),
    }));
    return;
  }

  // 只允许访问本目录下的文件（防目录穿越）
  const file = path.join(__dirname, path.normalize(url === '/' ? 'index.html' : url.slice(1)));
  if (!file.startsWith(__dirname + path.sep) && file !== INDEX_FILE) {
    res.writeHead(404, { 'Content-Type': 'text/plain; charset=utf-8' });
    res.end('not found');
    return;
  }

  fs.readFile(file, (err, buf) => {
    if (err) {
      res.writeHead(404, { 'Content-Type': 'text/plain; charset=utf-8' });
      res.end('not found');
      return;
    }
    res.writeHead(200, {
      'Content-Type': MIME[path.extname(file).toLowerCase()] || 'application/octet-stream',
      'Cache-Control': file === INDEX_FILE ? 'no-store' : 'no-cache',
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

// ---------------- 启动信息：局域网 / 异地分组 ----------------
function lanIPs() {
  const out = [];
  const ifaces = os.networkInterfaces();
  const VIRTUAL = /vmware|virtualbox|veth|vEthernet|loopback|docker|wsl|zerotier|^本地连接\*/i;
  for (const name of Object.keys(ifaces)) {
    for (const it of ifaces[name] || []) {
      if (it.family !== 'IPv4' || it.internal) continue;
      if (it.address.indexOf('169.254.') === 0) continue; // APIPA
      // Tailscale 用 100.64.0.0/10，这类地址不在同一局域网也能访问
      const ts = /^100\.(6[4-9]|[7-9][0-9]|1[01][0-9]|12[0-7])\./.test(it.address) || /tailscale|zerotier/i.test(name);
      out.push({ name, address: it.address, ts, fake: !ts && VIRTUAL.test(name) });
    }
  }
  return out.sort((a, b) => (b.ts - a.ts) || (a.fake - b.fake) || a.name.localeCompare(b.name));
}

server.on('error', (err) => {
  if (err.code === 'EADDRINUSE') {
    console.error(`启动失败：端口 ${PORT} 已被占用。`);
    console.error('  十有八九是服务已经在跑了，直接用浏览器打开 http://127.0.0.1:' + PORT + ' 试试。');
    console.error('  确认要重启：先执行  Get-NetTCPConnection -LocalPort ' + PORT + ' -State Listen | ForEach-Object { Stop-Process -Id $_.OwningProcess -Force }');
    console.error('  或者换个端口：  node chat-server.js 9096');
  } else {
    console.error('启动失败：', err.message);
  }
  process.exit(1);
});

server.listen(PORT, '0.0.0.0', () => {
  const ips = lanIPs();
  const ts = ips.filter(i => i.ts);
  const lan = ips.filter(i => !i.ts && !i.fake);
  const virt = ips.filter(i => !i.ts && i.fake);
  console.log('实时文字对话已启动');
  console.log(`  本机访问：http://127.0.0.1:${PORT}`);
  if (lan.length) {
    console.log('  同一局域网（同 WiFi / 内网）：');
    lan.forEach(i => console.log(`    http://${i.address}:${PORT}   (${i.name})`));
  }
  if (ts.length) {
    console.log('  异地访问（Tailscale 虚拟组网，对方装了 Tailscale 并加入同一网络即可）：');
    ts.forEach(i => console.log(`    http://${i.address}:${PORT}   (${i.name})`));
  }
  if (virt.length) {
    console.log('  虚拟网卡（一般用不到）：');
    virt.forEach(i => console.log(`    http://${i.address}:${PORT}   (${i.name})`));
  }
  if (!lan.length && !ts.length) console.log('  未检测到可用地址，请检查网络。');
  console.log(`  健康检查：http://127.0.0.1:${PORT}/health    防火墙需放行 TCP ${PORT}    按 Ctrl+C 停止`);
});
