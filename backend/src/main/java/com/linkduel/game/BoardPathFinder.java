package com.linkduel.game;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public final class BoardPathFinder {
    private static final int[][] DIRECTIONS = {{-1, 0}, {0, 1}, {1, 0}, {0, -1}};

    private BoardPathFinder() {
    }

    /**
     * Finds a path with at most two turns. A one-cell empty border is included,
     * which is the usual Link-Link rule allowing a line to travel around the edge.
     */
    public static PathResult find(List<String> board, int size, Position start, Position end) {
        validatePosition(start, size);
        validatePosition(end, size);
        if (start.equals(end)) return null;
        int startIndex = index(start, size);
        int endIndex = index(end, size);
        String first = board.get(startIndex);
        if (first == null || first.isBlank() || !first.equals(board.get(endIndex))) return null;

        int extent = size + 2;
        int[][][] bestTurns = new int[extent][extent][4];
        for (int[][] row : bestTurns) {
            for (int[] cell : row) Arrays.fill(cell, Integer.MAX_VALUE);
        }
        ArrayDeque<Node> queue = new ArrayDeque<>();
        queue.add(new Node(start.row() + 1, start.col() + 1, -1, 0,
                List.of(start)));

        while (!queue.isEmpty()) {
            Node current = queue.removeFirst();
            for (int direction = 0; direction < DIRECTIONS.length; direction++) {
                int turns = current.direction() == -1 || current.direction() == direction
                        ? current.turns() : current.turns() + 1;
                if (turns > 2) continue;
                int nextRow = current.row() + DIRECTIONS[direction][0];
                int nextCol = current.col() + DIRECTIONS[direction][1];
                if (nextRow < 0 || nextRow >= extent || nextCol < 0 || nextCol >= extent) continue;
                Position boardPosition = new Position(nextRow - 1, nextCol - 1);
                if (!isPassable(board, size, boardPosition, end)) continue;
                if (boardPosition.equals(end)) {
                    List<Position> path = new ArrayList<>(current.path());
                    path.add(boardPosition);
                    return new PathResult(path, turns);
                }
                if (bestTurns[nextRow][nextCol][direction] <= turns) continue;
                bestTurns[nextRow][nextCol][direction] = turns;
                List<Position> path = new ArrayList<>(current.path());
                path.add(boardPosition);
                queue.addLast(new Node(nextRow, nextCol, direction, turns, path));
            }
        }
        return null;
    }

    private static boolean isPassable(List<String> board, int size, Position position, Position end) {
        if (position.row() < 0 || position.row() >= size || position.col() < 0 || position.col() >= size) {
            return true;
        }
        if (position.equals(end)) return true;
        String value = board.get(index(position, size));
        return value == null || value.isBlank();
    }

    private static int index(Position position, int size) {
        return position.row() * size + position.col();
    }

    private static void validatePosition(Position position, int size) {
        if (position == null || position.row() < 0 || position.row() >= size
                || position.col() < 0 || position.col() >= size) {
            throw new IllegalArgumentException("Position is outside the board");
        }
    }

    private record Node(int row, int col, int direction, int turns, List<Position> path) {
    }

    public record Position(int row, int col) {
    }

    public record PathResult(List<Position> points, int turns) {
        public PathResult {
            points = Collections.unmodifiableList(new ArrayList<>(points));
        }
    }
}

