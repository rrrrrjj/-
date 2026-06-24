package com.example.chatroom.handler;

import com.example.chatroom.entity.Message;
import com.example.chatroom.repository.MessageRepository;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import java.io.IOException;
import java.util.Date;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class ChatWebSocketHandler extends TextWebSocketHandler {

    private final MessageRepository messageRepository;
    private final ConcurrentHashMap<String, WebSocketSession> sessions = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, String> sessionUsername = new ConcurrentHashMap<>();

    public ChatWebSocketHandler(MessageRepository messageRepository) {
        this.messageRepository = messageRepository;
    }

    @Override
    public void afterConnectionEstablished(WebSocketSession session) {
        sessions.put(session.getId(), session);
        System.out.println("新连接，当前在线：" + sessions.size());
    }

    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) throws Exception {
        String payload = message.getPayload();
        String sessionId = session.getId();

        if (!sessionUsername.containsKey(sessionId)) {
            // 第一条消息作为用户名
            String username = payload.trim();
            sessionUsername.put(sessionId, username);
            broadcastMessage("系统", username + " 加入了聊天室");
            return;
        }

        String username = sessionUsername.get(sessionId);
        // 保存消息到数据库
        Message msg = new Message(null, username, payload, new Date());
        messageRepository.save(msg);
        // 广播
        broadcastMessage(username, payload);
    }

    private void broadcastMessage(String username, String content) throws IOException {
        String msg = username + ": " + content;
        for (WebSocketSession s : sessions.values()) {
            if (s.isOpen()) {
                s.sendMessage(new TextMessage(msg));
            }
        }
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        String username = sessionUsername.remove(session.getId());
        sessions.remove(session.getId());
        if (username != null) {
            try {
                broadcastMessage("系统", username + " 离开了聊天室");
            } catch (IOException e) {
                e.printStackTrace();
            }
        }
        System.out.println("连接关闭，当前在线：" + sessions.size());
    }
}