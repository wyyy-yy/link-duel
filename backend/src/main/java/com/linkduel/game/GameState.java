package com.linkduel.game;

import java.time.Instant;
import java.util.List;
import java.util.Map;

public record GameState(
        String matchId,
        String roomId,
        int boardSize,
        List<String> initialBoard,
        Map<String, List<String>> playerBoards,
        Map<String, Integer> scores,
        Map<String, Long> boardVersions,
        String status,
        long sequence,
        Instant startedAt
) {
}

