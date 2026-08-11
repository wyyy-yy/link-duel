package com.linkduel.game;

import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

@Component
public class BoardGenerator {
    public static final int BOARD_SIZE = 6;
    public static final int TOTAL_PAIRS = BOARD_SIZE * BOARD_SIZE / 2;
    private static final int MAX_SHUFFLE_ATTEMPTS = 200;
    private static final List<String> SYMBOLS = List.of(
            "🍎", "🍋", "🍇", "🍉", "🍓", "🍒", "🥝", "🥑", "🍔",
            "🍕", "🍩", "🍪", "🐶", "🐱", "🦊", "🐼", "⭐", "🌈"
    );
    private final Random random;
    private final int maxShuffleAttempts;

    public BoardGenerator() {
        this(new Random(), MAX_SHUFFLE_ATTEMPTS);
    }

    BoardGenerator(Random random, int maxShuffleAttempts) {
        this.random = random;
        this.maxShuffleAttempts = Math.max(0, maxShuffleAttempts);
    }

    public List<String> generate() {
        List<String> symbols = new ArrayList<>(BOARD_SIZE * BOARD_SIZE);
        for (String symbol : SYMBOLS) {
            symbols.add(symbol);
            symbols.add(symbol);
        }
        return shuffleUntilSolvable(symbols, BOARD_SIZE);
    }

    public List<String> reshuffleRemaining(List<String> board, int size) {
        validatePairedBoard(board, size);
        List<String> symbolsAndBlanks = new ArrayList<>(board);
        return shuffleUntilSolvable(symbolsAndBlanks, size);
    }

    private List<String> shuffleUntilSolvable(List<String> values, int size) {
        for (int attempt = 0; attempt < maxShuffleAttempts; attempt++) {
            List<String> candidate = new ArrayList<>(values);
            Collections.shuffle(candidate, random);
            if (BoardAnalyzer.isFullySolvable(candidate, size)) return candidate;
        }
        return adjacentPairFallback(values, size);
    }

    private List<String> adjacentPairFallback(List<String> values, int size) {
        List<String> pairSymbols = values.stream()
                .filter(value -> value != null && !value.isBlank())
                .distinct()
                .collect(java.util.stream.Collectors.toCollection(ArrayList::new));
        Collections.shuffle(pairSymbols, random);
        List<Integer> slots = new ArrayList<>();
        for (int row = 0; row < size; row++) {
            for (int col = 0; col < size; col += 2) slots.add(row * size + col);
        }
        Collections.shuffle(slots, random);
        List<String> board = new ArrayList<>(Collections.nCopies(size * size, ""));
        for (int i = 0; i < pairSymbols.size(); i++) {
            int firstIndex = slots.get(i);
            board.set(firstIndex, pairSymbols.get(i));
            board.set(firstIndex + 1, pairSymbols.get(i));
        }
        return board;
    }

    private void validatePairedBoard(List<String> board, int size) {
        if (board == null || size <= 0 || size % 2 != 0 || board.size() != size * size) {
            throw new IllegalArgumentException("Board dimensions do not match its size");
        }
        Map<String, Integer> counts = new HashMap<>();
        for (String value : board) {
            if (value != null && !value.isBlank()) counts.merge(value, 1, Integer::sum);
        }
        if (counts.values().stream().anyMatch(count -> count != 2)) {
            throw new IllegalArgumentException("Remaining board symbols must stay paired");
        }
    }
}
