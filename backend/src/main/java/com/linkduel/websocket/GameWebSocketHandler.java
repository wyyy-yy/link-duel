package com.linkduel.websocket;

import org.springframework.stereotype.Component;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;
import com.linkduel.auth.AuthenticatedUser;

import java.util.Map;
import java.util.Collection;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/** Initial transport only. Room routing and authoritative game events are added in the game phase. */
@Component
public class GameWebSocketHandler extends TextWebSocketHandler {

    private final Map<String, WebSocketSession> sessions = new ConcurrentHashMap<>();
    private final Map<Long, Set<String>> userSessions = new ConcurrentHashMap<>();
    private final StringRedisTemplate redis;

    public GameWebSocketHandler(StringRedisTemplate redis) {
        this.redis = redis;
    }

    @Override
    public void afterConnectionEstablished(WebSocketSession session) {
        sessions.put(session.getId(), session);
        AuthenticatedUser user = (AuthenticatedUser) session.getAttributes().get("user");
        if (user != null) {
            session.getAttributes().put("userId", user.id());
            userSessions.computeIfAbsent(user.id(), ignored -> ConcurrentHashMap.newKeySet()).add(session.getId());
            touchPresence(user.id(), "ONLINE");
        }
    }

    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) throws Exception {
        if ("PING".equalsIgnoreCase(message.getPayload())) {
            Object userId = session.getAttributes().get("userId");
            if (userId instanceof Long id) touchPresence(id, "ONLINE");
            session.sendMessage(new TextMessage("PONG"));
        }
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        sessions.remove(session.getId());
        Object userId = session.getAttributes().get("userId");
        if (userId instanceof Long id) {
            Set<String> ids = userSessions.get(id);
            if (ids != null) {
                ids.remove(session.getId());
                if (ids.isEmpty()) userSessions.remove(id);
            }
            touchPresence(id, "DISCONNECTED");
        }
    }

    public void sendToUsers(Collection<Long> userIds, String payload) {
        TextMessage message = new TextMessage(payload);
        for (Long userId : userIds) {
            for (String sessionId : userSessions.getOrDefault(userId, Set.of())) {
                WebSocketSession session = sessions.get(sessionId);
                if (session == null || !session.isOpen()) continue;
                try {
                    session.sendMessage(message);
                } catch (Exception ignored) {
                    // Connection close callback will remove dead sessions.
                }
            }
        }
    }

    private void touchPresence(Long userId, String status) {
        String key = "user:" + userId + ":presence";
        redis.opsForHash().put(key, "status", status);
        redis.opsForHash().put(key, "lastSeen", String.valueOf(System.currentTimeMillis()));
        redis.expire(key, java.time.Duration.ofMinutes(30));
    }
}
