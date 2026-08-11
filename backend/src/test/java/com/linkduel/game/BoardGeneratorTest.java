package com.linkduel.game;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.function.Function;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BoardGeneratorTest {
    @Test
    void generatesThirtySixCellsInEighteenPairs() {
        List<String> board = new BoardGenerator().generate();

        assertEquals(36, board.size());
        Map<String, Long> counts = board.stream().collect(Collectors.groupingBy(Function.identity(), Collectors.counting()));
        assertEquals(18, counts.size());
        assertEquals(List.of(2L), counts.values().stream().distinct().toList());
    }

    @Test
    void copiesTheSameTemplateIntoIndependentBoards() {
        List<String> template = new BoardGenerator().generate();
        List<String> playerA = new java.util.ArrayList<>(template);
        List<String> playerB = new java.util.ArrayList<>(template);

        assertEquals(playerA, playerB);
        assertNotSame(playerA, playerB);
        playerA.set(0, "");
        assertEquals(template, playerB);
    }

    @Test
    void everyGeneratedBoardCanBeCompletelyCleared() {
        BoardGenerator generator = new BoardGenerator();

        for (int i = 0; i < 50; i++) {
            assertTrue(BoardAnalyzer.isFullySolvable(generator.generate(), BoardGenerator.BOARD_SIZE));
        }
    }

    @Test
    void fallbackLayoutIsAlwaysSolvable() {
        List<String> board = new BoardGenerator(new Random(1), 0).generate();

        assertTrue(BoardAnalyzer.isFullySolvable(board, BoardGenerator.BOARD_SIZE));
    }

    @Test
    void reshufflePreservesTilesAndBlanksButRemovesDeadlock() {
        List<String> deadlocked = BoardAnalyzerTest.deadlockedPartialBoard();
        BoardGenerator generator = new BoardGenerator(new Random(2), 0);

        List<String> reshuffled = generator.reshuffleRemaining(deadlocked, BoardGenerator.BOARD_SIZE);

        assertEquals(frequencies(deadlocked), frequencies(reshuffled));
        assertEquals(deadlocked.stream().filter(String::isBlank).count(),
                reshuffled.stream().filter(String::isBlank).count());
        assertTrue(BoardAnalyzer.isFullySolvable(reshuffled, BoardGenerator.BOARD_SIZE));
    }

    private static Map<String, Long> frequencies(List<String> board) {
        return board.stream().collect(Collectors.groupingBy(Function.identity(), Collectors.counting()));
    }
}
