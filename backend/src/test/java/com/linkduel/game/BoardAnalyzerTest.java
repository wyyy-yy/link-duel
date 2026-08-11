package com.linkduel.game;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BoardAnalyzerTest {
    @Test
    void findsLegalMoveAndIgnoresClearedCells() {
        List<String> board = List.of(
                "A", "A", "", "",
                "", "", "", "",
                "", "", "", "",
                "", "", "", ""
        );

        assertTrue(BoardAnalyzer.findAnyMove(board, 4).isPresent());
        assertTrue(BoardAnalyzer.isFullySolvable(board, 4));
    }

    @Test
    void detectsDeadlockedPartialBoard() {
        List<String> board = deadlockedPartialBoard();

        var move = BoardAnalyzer.findAnyMove(board, 6);
        assertTrue(move.isEmpty(), () -> "Unexpected move: " + move);
        assertFalse(BoardAnalyzer.isFullySolvable(board, 6));
    }

    static List<String> deadlockedPartialBoard() {
        List<String> values = new ArrayList<>();
        for (char symbol = 'A'; symbol <= 'N'; symbol++) {
            values.add(String.valueOf(symbol));
            values.add(String.valueOf(symbol));
        }
        values.addAll(Collections.nCopies(8, ""));
        Random random = new Random(20260812L);
        for (int attempt = 0; attempt < 100_000; attempt++) {
            List<String> candidate = new ArrayList<>(values);
            Collections.shuffle(candidate, random);
            if (BoardAnalyzer.findAnyMove(candidate, 6).isEmpty()) return List.copyOf(candidate);
        }
        throw new AssertionError("Unable to create a deterministic deadlocked fixture");
    }
}
