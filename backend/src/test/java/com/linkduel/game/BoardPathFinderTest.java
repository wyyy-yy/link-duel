package com.linkduel.game;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertEquals;

class BoardPathFinderTest {
    @Test
    void acceptsStraightPath() {
        List<String> board = List.of(
                "A", "", "", "A",
                "", "", "", "",
                "", "", "", "",
                "", "", "", ""
        );
        assertEquals(0, BoardPathFinder.find(board, 4,
                new BoardPathFinder.Position(0, 0), new BoardPathFinder.Position(0, 3)).turns());
    }

    @Test
    void rejectsDifferentSymbols() {
        List<String> board = List.of(
                "A", "", "", "B",
                "", "", "", "",
                "", "", "", "",
                "", "", "", ""
        );
        assertNull(BoardPathFinder.find(board, 4, new BoardPathFinder.Position(0, 0), new BoardPathFinder.Position(0, 3)));
    }

    @Test
    void rejectsFullyBlockedPair() {
        List<String> board = List.of(
                "B", "B", "B", "B",
                "B", "A", "B", "B",
                "B", "B", "A", "B",
                "B", "B", "B", "B"
        );
        assertNull(BoardPathFinder.find(board, 4, new BoardPathFinder.Position(1, 1), new BoardPathFinder.Position(2, 2)));
    }

    @Test
    void acceptsTwoTurnPathAroundOuterBorder() {
        List<String> board = List.of(
                "A", "B", "B", "A",
                "", "", "", "",
                "", "", "", "",
                "", "", "", ""
        );
        assertEquals(2, BoardPathFinder.find(board, 4,
                new BoardPathFinder.Position(0, 0), new BoardPathFinder.Position(0, 3)).turns());
    }

    @Test
    void acceptsOneTurnPath() {
        List<String> board = filledBoard(6);
        set(board, 1, 1, "A");
        set(board, 3, 3, "A");
        set(board, 1, 2, "");
        set(board, 1, 3, "");
        set(board, 2, 3, "");
        assertEquals(1, BoardPathFinder.find(board, 6,
                new BoardPathFinder.Position(1, 1), new BoardPathFinder.Position(3, 3)).turns());
    }

    @Test
    void acceptsExactlyTwoTurnPath() {
        List<String> board = filledBoard(6);
        set(board, 1, 1, "A");
        set(board, 3, 3, "A");
        set(board, 1, 2, "");
        set(board, 2, 2, "");
        set(board, 3, 2, "");
        assertEquals(2, BoardPathFinder.find(board, 6,
                new BoardPathFinder.Position(1, 1), new BoardPathFinder.Position(3, 3)).turns());
    }

    @Test
    void rejectsPathThatNeedsThreeTurns() {
        List<String> board = filledBoard(6);
        set(board, 1, 1, "A");
        set(board, 4, 4, "A");
        set(board, 1, 2, "");
        set(board, 1, 3, "");
        set(board, 2, 3, "");
        set(board, 3, 3, "");
        set(board, 3, 4, "");
        assertNull(BoardPathFinder.find(board, 6,
                new BoardPathFinder.Position(1, 1), new BoardPathFinder.Position(4, 4)));
    }

    private static List<String> filledBoard(int size) {
        return new java.util.ArrayList<>(java.util.Collections.nCopies(size * size, "B"));
    }

    private static void set(List<String> board, int row, int col, String value) {
        board.set(row * 6 + col, value);
    }
}
