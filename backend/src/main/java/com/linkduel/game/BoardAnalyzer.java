package com.linkduel.game;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Finds legal moves and verifies that a board can be completely cleared. */
public final class BoardAnalyzer {
    private BoardAnalyzer() {
    }

    public static Optional<Move> findAnyMove(List<String> board, int size) {
        validateBoard(board, size);
        for (int firstIndex = 0; firstIndex < board.size(); firstIndex++) {
            String firstValue = board.get(firstIndex);
            if (firstValue == null || firstValue.isBlank()) continue;
            for (int secondIndex = firstIndex + 1; secondIndex < board.size(); secondIndex++) {
                if (!firstValue.equals(board.get(secondIndex))) continue;
                BoardPathFinder.Position first = position(firstIndex, size);
                BoardPathFinder.Position second = position(secondIndex, size);
                BoardPathFinder.PathResult path = BoardPathFinder.find(board, size, first, second);
                if (path != null) return Optional.of(new Move(first, second, path));
            }
        }
        return Optional.empty();
    }

    public static boolean isFullySolvable(List<String> board, int size) {
        validateBoard(board, size);
        List<String> simulated = new ArrayList<>(board);
        while (hasTiles(simulated)) {
            Optional<Move> move = findAnyMove(simulated, size);
            if (move.isEmpty()) return false;
            simulated.set(index(move.get().first(), size), "");
            simulated.set(index(move.get().second(), size), "");
        }
        return true;
    }

    private static boolean hasTiles(List<String> board) {
        return board.stream().anyMatch(value -> value != null && !value.isBlank());
    }

    private static BoardPathFinder.Position position(int index, int size) {
        return new BoardPathFinder.Position(index / size, index % size);
    }

    private static int index(BoardPathFinder.Position position, int size) {
        return position.row() * size + position.col();
    }

    private static void validateBoard(List<String> board, int size) {
        if (board == null || size <= 0 || board.size() != size * size) {
            throw new IllegalArgumentException("Board dimensions do not match its size");
        }
    }

    public record Move(BoardPathFinder.Position first, BoardPathFinder.Position second,
                       BoardPathFinder.PathResult path) {
    }
}
