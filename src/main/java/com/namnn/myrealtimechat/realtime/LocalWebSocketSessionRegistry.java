package com.namnn.myrealtimechat.realtime;

import org.springframework.stereotype.Component;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class LocalWebSocketSessionRegistry {
    private final ConcurrentHashMap<Long, Set<String>> sessions = new ConcurrentHashMap<>();

    public void add(Long userId, String sessionId) {
        sessions.computeIfAbsent(userId, ignored -> ConcurrentHashMap.newKeySet()).add(sessionId);
    }

    public boolean remove(Long userId, String sessionId) {
        Set<String> userSessions = sessions.get(userId);
        if (userSessions == null) {
            return false;
        }
        userSessions.remove(sessionId);
        if (userSessions.isEmpty()) {
            sessions.remove(userId, userSessions);
            return true;
        }
        return false;
    }

    public boolean hasUser(Long userId) {
        return sessions.containsKey(userId);
    }

    public Set<Long> connectedUsers() {
        return Set.copyOf(sessions.keySet());
    }
}
