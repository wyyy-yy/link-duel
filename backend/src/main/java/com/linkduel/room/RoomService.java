package com.linkduel.room;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;

@Service
public class RoomService {
    private static final Duration ROOM_TTL = Duration.ofHours(2);
    private static final String ROOM_PREFIX = "room:";
    private static final String USER_ROOM_PREFIX = "user:";

    private final StringRedisTemplate redis;
    private final ObjectMapper objectMapper;

    public RoomService(StringRedisTemplate redis, ObjectMapper objectMapper) {
        this.redis = redis;
        this.objectMapper = objectMapper;
    }

    public void save(RoomState room) {
        try {
            String json = objectMapper.writeValueAsString(room);
            redis.opsForValue().set(roomKey(room.roomId()), json, ROOM_TTL);
            redis.opsForValue().set(userRoomKey(room.playerA().id()), room.roomId(), ROOM_TTL);
            redis.opsForValue().set(userRoomKey(room.playerB().id()), room.roomId(), ROOM_TTL);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Unable to serialize room state", exception);
        }
    }

    public RoomState findById(String roomId) {
        String json = redis.opsForValue().get(roomKey(roomId));
        if (json == null) {
            return null;
        }
        try {
            return objectMapper.readValue(json, RoomState.class);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Unable to deserialize room state", exception);
        }
    }

    public RoomState findByUser(Long userId) {
        String roomId = redis.opsForValue().get(userRoomKey(userId));
        return roomId == null ? null : findById(roomId);
    }

    public void leave(Long userId) {
        redis.delete(userRoomKey(userId));
    }

    public String roomKey(String roomId) {
        return ROOM_PREFIX + roomId;
    }

    public String userRoomKey(Long userId) {
        return USER_ROOM_PREFIX + userId + ":room";
    }
}
