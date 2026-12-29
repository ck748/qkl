package com.ggbond.defectdetection.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import java.io.IOException;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 协同对话（局域网实时文字对话）服务端。
 * 替代原先独立运行的 test/chat/chat-server.js：复用后端 8081 端口，无需额外进程。
 * 协议与旧版一致，纯 JSON 文本帧、无状态广播、不保存历史：
 * 客户端 -> 服务端：join{name} / chat{text} / typing / ping
 * 服务端 -> 客户端：welcome / joined / members / system / chat / pong
 */
@Slf4j
@Component
public class ChatWebSocketHandler extends TextWebSocketHandler {

    /** 单条消息最大长度，防止粘贴大段文本刷爆带宽 */
    private static final int MAX_TEXT = 2000;
    /** 昵称最大长度 */
    private static final int MAX_NAME = 16;
    /** 成员标识色，按加入顺序循环取 */
    private static final String[] COLORS = {
            "#2563eb", "#059669", "#d97706", "#7c3aed",
            "#db2777", "#0891b2", "#dc2626", "#4f46e5"
    };

    private final ObjectMapper mapper = new ObjectMapper();
    private final Map<WebSocketSession, Member> members = new ConcurrentHashMap<>();
    private final AtomicInteger seq = new AtomicInteger();

    /** 一个在线成员 */
    private static class Member {
        String id;
        String name = "";
        String color;
        String ip;

        Map<String, Object> toMap() {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", id);
            m.put("name", name);
            m.put("color", color);
            return m;
        }
    }

    @Override
    public void afterConnectionEstablished(WebSocketSession session) {
        Member me = new Member();
        // 序号只取一次：分开调用 incrementAndGet/get 会被并发连接抢到同一个色号
        int no = seq.incrementAndGet();
        me.id = "u" + no;
        me.color = COLORS[(no - 1) % COLORS.length];
        me.ip = resolveIp(session);
        members.put(session, me);

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("type", "welcome");
        payload.put("you", me.toMap());
        payload.put("ip", me.ip);
        payload.put("ts", System.currentTimeMillis());
        sendText(session, payload);
        log.info("[chat] {} 建立连接，当前在线 {}", me.ip, members.size());
    }

    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) {
        Member me = members.get(session);
        if (me == null) {
            return;
        }
        Map<String, Object> msg;
        try {
            msg = mapper.readValue(message.getPayload(), Map.class);
        } catch (Exception e) {
            return;
        }
        if (msg == null || msg.get("type") == null) {
            return;
        }
        String type = String.valueOf(msg.get("type"));

        switch (type) {
            case "join": {
                String old = me.name;
                String name = trim(String.valueOf(msg.getOrDefault("name", "")), MAX_NAME);
                if (name.isEmpty()) {
                    name = "访客" + me.id.substring(1);
                }
                me.name = name;

                Map<String, Object> ack = new LinkedHashMap<>();
                ack.put("type", "joined");
                ack.put("you", me.toMap());
                sendText(session, ack);

                broadcastMembers();
                broadcastSystem(old.isEmpty() || old.equals(name)
                        ? name + " 加入了对话（" + me.ip + "）"
                        : old + " 改名为 " + name);
                break;
            }
            case "chat": {
                String text = trim(String.valueOf(msg.getOrDefault("text", "")), MAX_TEXT);
                if (text.isEmpty()) {
                    return;
                }
                Map<String, Object> out = new LinkedHashMap<>();
                out.put("type", "chat");
                out.put("id", me.id);
                out.put("name", me.name.isEmpty() ? "未命名" : me.name);
                out.put("color", me.color);
                out.put("text", text);
                out.put("ts", System.currentTimeMillis());
                broadcast(out, null);
                break;
            }
            case "typing": {
                Map<String, Object> out = new LinkedHashMap<>();
                out.put("type", "typing");
                out.put("id", me.id);
                out.put("name", me.name);
                out.put("ts", System.currentTimeMillis());
                broadcast(out, session);
                break;
            }
            case "ping": {
                Map<String, Object> out = new LinkedHashMap<>();
                out.put("type", "pong");
                out.put("ts", System.currentTimeMillis());
                sendText(session, out);
                break;
            }
            default:
                break;
        }
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        Member me = members.remove(session);
        if (me != null && !me.name.isEmpty()) {
            broadcastMembers();
            broadcastSystem(me.name + " 离开了对话");
        }
        log.info("[chat] {} 断开连接，当前在线 {}", me == null ? "-" : me.ip, members.size());
    }

    @Override
    public void handleTransportError(WebSocketSession session, Throwable exception) {
        log.debug("[chat] 传输异常：{}", exception.getMessage());
    }

    /** 当前在线人数，供 /chat/online 之类接口或健康检查使用 */
    public int onlineCount() {
        return members.size();
    }

    /** 在线成员列表（时间序不稳定，前端按 id 排序展示） */
    public List<Map<String, Object>> onlineMembers() {
        List<Map<String, Object>> list = new ArrayList<>();
        for (Member m : members.values()) {
            list.add(m.toMap());
        }
        return list;
    }

    // ---------------- 内部工具 ----------------

    private void broadcastMembers() {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("type", "members");
        out.put("members", onlineMembers());
        out.put("ts", System.currentTimeMillis());
        broadcast(out, null);
    }

    private void broadcastSystem(String text) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("type", "system");
        out.put("text", text);
        out.put("ts", System.currentTimeMillis());
        broadcast(out, null);
    }

    private void broadcast(Map<String, Object> payload, WebSocketSession except) {
        String json;
        try {
            json = mapper.writeValueAsString(payload);
        } catch (Exception e) {
            return;
        }
        for (Map.Entry<WebSocketSession, Member> entry : members.entrySet()) {
            WebSocketSession s = entry.getKey();
            if (s == except || !s.isOpen()) {
                continue;
            }
            try {
                // WebSocketSession 并发写不安全，按会话加锁
                synchronized (s) {
                    s.sendMessage(new TextMessage(json));
                }
            } catch (Exception e) {
                log.debug("[chat] 发送失败，忽略该会话：{}", e.getMessage());
            }
        }
    }

    private void sendText(WebSocketSession session, Map<String, Object> payload) {
        if (!session.isOpen()) {
            return;
        }
        try {
            String json = mapper.writeValueAsString(payload);
            synchronized (session) {
                session.sendMessage(new TextMessage(json));
            }
        } catch (Exception e) {
            log.debug("[chat] 单发失败：{}", e.getMessage());
        }
    }

    private static String trim(String raw, int max) {
        if (raw == null || "null".equals(raw)) {
            return "";
        }
        String s = raw.trim();
        return s.length() > max ? s.substring(0, max) : s;
    }

    private static String resolveIp(WebSocketSession session) {
        if (session.getRemoteAddress() != null) {
            String addr = session.getRemoteAddress().toString();
            int idx = addr.lastIndexOf(':');
            return idx > 0 ? addr.substring(0, idx).replace("/", "") : addr.replace("/", "");
        }
        return LocalTime.now().toString();
    }

    /** 预留：关闭全部连接（例如系统维护时） */
    public void closeAll() throws IOException {
        for (WebSocketSession s : members.keySet()) {
            s.close();
        }
    }
}
