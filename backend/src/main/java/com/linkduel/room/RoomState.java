package com.linkduel.room;

import java.time.Instant;

public record RoomState(
        String roomId,
        String matchId,
        String status,
        PlayerState playerA,
        PlayerState playerB,
        Instant createdAt
) {
    public record PlayerState(Long id, String email, String displayName, int rating) {
    }
}

