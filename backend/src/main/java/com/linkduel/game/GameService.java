package com.linkduel.game;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.linkduel.room.RoomState;
import com.linkduel.match.SettlementService;
import com.linkduel.match.MatchRepository;
import com.linkduel.websocket.GameWebSocketHandler;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;

@Service
public class GameService {
    private static final int ELIMINATION_SCORE = 2;
    private static final int WIN_BONUS = 10;
    private static final Duration GAME_TTL = Duration.ofHours(2);
    private static final Duration LOCK_TTL = Duration.ofSeconds(5);

    private final StringRedisTemplate redis;
    private final ObjectMapper objectMapper;
    private final BoardGenerator boardGenerator;
    private final GameWebSocketHandler webSocketHandler;
    private final SettlementService settlementService;
    private final MatchRepository matchRepository;

    public GameService(StringRedisTemplate redis, ObjectMapper objectMapper, BoardGenerator boardGenerator,
                       GameWebSocketHandler webSocketHandler, SettlementService settlementService,
                       MatchRepository matchRepository) {
        this.redis = redis;
        this.objectMapper = objectMapper;
        this.boardGenerator = boardGenerator;
        this.webSocketHandler = webSocketHandler;
        this.settlementService = settlementService;
        this.matchRepository = matchRepository;
    }

    public void create(RoomState room) {
        List<String> initialBoard = boardGenerator.generate();
        Map<String, List<String>> boards = new HashMap<>();
        boards.put(userKey(room.playerA().id()), new ArrayList<>(initialBoard));
        boards.put(userKey(room.playerB().id()), new ArrayList<>(initialBoard));
        Map<String, Integer> scores = Map.of(
                userKey(room.playerA().id()), 0,
                userKey(room.playerB().id()), 0);
        Map<String, Long> versions = Map.of(
                userKey(room.playerA().id()), 0L,
                userKey(room.playerB().id()), 0L);
        save(new GameState(room.matchId(), room.roomId(), BoardGenerator.BOARD_SIZE,
                new ArrayList<>(initialBoard), boards,
                scores, versions, "PLAYING", 0, Instant.now()));
    }

    public GameSnapshot snapshot(String matchId, Long userId) {
        GameState state = requireState(matchId);
        return snapshot(state, userId);
    }

    public EliminationResponse eliminate(String matchId, Long userId, EliminationCommand command) {
        EliminationResponse cached = readCachedResponse(matchId, command.requestId());
        if (cached != null) return cached;
        return withGameLock(matchId, () -> {
            EliminationResponse insideLockCached = readCachedResponse(matchId, command.requestId());
            if (insideLockCached != null) return insideLockCached;
            GameState state = requireState(matchId);
            if (!"PLAYING".equals(state.status())) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Game is not running");
            }
            String playerKey = userKey(userId);
            List<String> currentBoard = state.playerBoards().get(playerKey);
            if (currentBoard == null) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Player is not in this game");
            }
            long currentVersion = state.boardVersions().getOrDefault(playerKey, 0L);
            if (command.boardVersion() != currentVersion) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Board version is stale");
            }
            BoardPathFinder.PathResult path;
            try {
                path = BoardPathFinder.find(currentBoard, state.boardSize(), command.first(), command.second());
            } catch (IllegalArgumentException exception) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, exception.getMessage());
            }
            if (path == null) {
                throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY,
                        "Tiles do not match or cannot be connected within two turns");
            }

            List<String> updatedBoard = new ArrayList<>(currentBoard);
            updatedBoard.set(index(command.first(), state.boardSize()), "");
            updatedBoard.set(index(command.second(), state.boardSize()), "");
            Map<String, List<String>> boards = new HashMap<>(state.playerBoards());
            Map<String, Integer> scores = new HashMap<>(state.scores());
            int score = scores.getOrDefault(playerKey, 0) + ELIMINATION_SCORE;
            scores.put(playerKey, score);
            Map<String, Long> versions = new HashMap<>(state.boardVersions());
            versions.put(playerKey, currentVersion + 1);
            int remaining = remaining(updatedBoard);
            String status = remaining == 0 ? "FINISHED" : "PLAYING";
            boolean reshuffled = false;
            if (remaining > 0 && BoardAnalyzer.findAnyMove(updatedBoard, state.boardSize()).isEmpty()) {
                updatedBoard = boardGenerator.reshuffleRemaining(updatedBoard, state.boardSize());
                reshuffled = true;
            }
            boards.put(playerKey, updatedBoard);
            Long winnerId = null;
            if (remaining == 0) {
                score += WIN_BONUS;
                scores.put(playerKey, score);
                winnerId = userId;
            }
            GameState updated = new GameState(state.matchId(), state.roomId(), state.boardSize(),
                    state.initialBoard(), boards, scores, versions, status, state.sequence() + 1, state.startedAt());
            save(updated);
            if ("FINISHED".equals(status)) {
                settlementService.settle(updated.matchId(), userId, updated.scores());
            }

            GameSnapshot snapshot = snapshot(updated, userId);
            EliminationResponse response = new EliminationResponse(command.requestId(), path.points(), reshuffled, snapshot);
            cacheResponse(matchId, command.requestId(), response);
            broadcast(updated, userId, command, path, score, remaining, winnerId, reshuffled);
            return response;
        });
    }

    public RecoveryResponse recoverIfStuck(String matchId, Long userId) {
        return withGameLock(matchId, () -> {
            GameState state = requireState(matchId);
            String playerKey = userKey(userId);
            List<String> board = state.playerBoards().get(playerKey);
            if (board == null) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Player is not in this game");
            }
            if (!"PLAYING".equals(state.status()) || remaining(board) == 0
                    || BoardAnalyzer.findAnyMove(board, state.boardSize()).isPresent()) {
                return new RecoveryResponse(false, snapshot(state, userId));
            }

            List<String> reshuffledBoard = boardGenerator.reshuffleRemaining(board, state.boardSize());
            Map<String, List<String>> boards = new HashMap<>(state.playerBoards());
            boards.put(playerKey, reshuffledBoard);
            Map<String, Long> versions = new HashMap<>(state.boardVersions());
            long boardVersion = versions.getOrDefault(playerKey, 0L) + 1;
            versions.put(playerKey, boardVersion);
            GameState updated = new GameState(state.matchId(), state.roomId(), state.boardSize(),
                    state.initialBoard(), boards, state.scores(), versions, state.status(),
                    state.sequence() + 1, state.startedAt());
            save(updated);
            broadcastReshuffle(updated, userId, boardVersion);
            return new RecoveryResponse(true, snapshot(updated, userId));
        });
    }

    private GameSnapshot snapshot(GameState state, Long userId) {
        String playerKey = userKey(userId);
        List<String> board = state.playerBoards().get(playerKey);
        if (board == null) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Player is not in this game");
        String opponentKey = state.playerBoards().keySet().stream()
                .filter(key -> !key.equals(playerKey)).findFirst().orElseThrow();
        Long winnerId = matchRepository.findById(state.matchId()).map(com.linkduel.match.Match::getWinnerId).orElse(null);
        int totalPairs = state.boardSize() * state.boardSize() / 2;
        return new GameSnapshot(state.matchId(), state.roomId(), state.boardSize(), new ArrayList<>(board),
                state.scores().getOrDefault(playerKey, 0), state.scores().getOrDefault(opponentKey, 0),
                remaining(board), remaining(state.playerBoards().get(opponentKey)),
                totalPairs, eliminatedPairs(board, totalPairs),
                eliminatedPairs(state.playerBoards().get(opponentKey), totalPairs),
                state.boardVersions().getOrDefault(playerKey, 0L), state.sequence(), state.status(), winnerId);
    }

    private void broadcast(GameState state, Long actorId, EliminationCommand command,
                           BoardPathFinder.PathResult path, int score, int remaining, Long winnerId,
                           boolean reshuffled) {
        List<Long> users = state.playerBoards().keySet().stream().map(Long::valueOf).toList();
        GameEvent event = new GameEvent("ELIMINATION_ACCEPTED", UUID.randomUUID().toString(), state.sequence(),
                state.matchId(), actorId, command.first(), command.second(), path.points(), score, remaining,
                (state.boardSize() * state.boardSize() - remaining) / 2, state.status(), winnerId, reshuffled);
        List<Long> eliminationRecipients = reshuffled
                ? users.stream().filter(id -> !id.equals(actorId)).toList()
                : users;
        try {
            webSocketHandler.sendToUsers(eliminationRecipients, objectMapper.writeValueAsString(event));
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Unable to serialize game event", exception);
        }
        if (reshuffled) {
            broadcastReshuffle(state, actorId, state.boardVersions().getOrDefault(userKey(actorId), 0L));
        }
    }

    private void broadcastReshuffle(GameState state, Long actorId, long boardVersion) {
        BoardReshuffledEvent event = new BoardReshuffledEvent("BOARD_RESHUFFLED", UUID.randomUUID().toString(),
                state.sequence(), state.matchId(), actorId, boardVersion);
        try {
            webSocketHandler.sendToUsers(List.of(actorId), objectMapper.writeValueAsString(event));
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Unable to serialize board reshuffle event", exception);
        }
    }

    private GameState requireState(String matchId) {
        String json = redis.opsForValue().get(stateKey(matchId));
        if (json == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Game not found");
        try {
            return objectMapper.readValue(json, GameState.class);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Unable to deserialize game state", exception);
        }
    }

    private void save(GameState state) {
        try {
            redis.opsForValue().set(stateKey(state.matchId()), objectMapper.writeValueAsString(state), GAME_TTL);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Unable to serialize game state", exception);
        }
    }

    private EliminationResponse readCachedResponse(String matchId, String requestId) {
        String json = redis.opsForValue().get(requestKey(matchId, requestId));
        if (json == null) return null;
        try {
            return objectMapper.readValue(json, EliminationResponse.class);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Unable to deserialize idempotent response", exception);
        }
    }

    private void cacheResponse(String matchId, String requestId, EliminationResponse response) {
        try {
            redis.opsForValue().set(requestKey(matchId, requestId), objectMapper.writeValueAsString(response), GAME_TTL);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Unable to serialize idempotent response", exception);
        }
    }

    private <T> T withGameLock(String matchId, Supplier<T> operation) {
        String key = lockKey(matchId);
        String token = UUID.randomUUID().toString();
        long deadline = System.currentTimeMillis() + 4000;
        while (System.currentTimeMillis() < deadline) {
            if (Boolean.TRUE.equals(redis.opsForValue().setIfAbsent(key, token, LOCK_TTL))) {
                try {
                    return operation.get();
                } finally {
                    DefaultRedisScript<Long> script = new DefaultRedisScript<>(
                            "if redis.call('get', KEYS[1]) == ARGV[1] then return redis.call('del', KEYS[1]) else return 0 end",
                            Long.class);
                    redis.execute(script, List.of(key), token);
                }
            }
            try {
                Thread.sleep(30);
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException("Interrupted while waiting for game lock", exception);
            }
        }
        throw new ResponseStatusException(HttpStatus.CONFLICT, "Game is busy, please retry");
    }

    private int remaining(List<String> board) {
        return (int) board.stream().filter(value -> value != null && !value.isBlank()).count();
    }

    private int eliminatedPairs(List<String> board, int totalPairs) {
        return totalPairs - remaining(board) / 2;
    }

    private int index(BoardPathFinder.Position position, int size) {
        return position.row() * size + position.col();
    }

    private String userKey(Long userId) { return String.valueOf(userId); }
    private String stateKey(String matchId) { return "game:" + matchId + ":state"; }
    private String lockKey(String matchId) { return "game:" + matchId + ":lock"; }
    private String requestKey(String matchId, String requestId) { return "game:" + matchId + ":request:" + requestId; }

    public record EliminationCommand(String requestId, long boardVersion,
                                     BoardPathFinder.Position first, BoardPathFinder.Position second) {
    }

    public record GameSnapshot(String matchId, String roomId, int boardSize, List<String> board,
                               int score, int opponentScore, int remaining, int opponentRemaining,
                               int totalPairs, int eliminatedPairs, int opponentEliminatedPairs,
                               long boardVersion, long sequence, String status, Long winnerId) {
    }

    public record EliminationResponse(String requestId, List<BoardPathFinder.Position> path,
                                      boolean reshuffled, GameSnapshot snapshot) {
    }

    public record RecoveryResponse(boolean reshuffled, GameSnapshot snapshot) {
    }

    public record GameEvent(String type, String eventId, long sequence, String matchId, Long actorId,
                            BoardPathFinder.Position first, BoardPathFinder.Position second,
                            List<BoardPathFinder.Position> path, int score, int remaining,
                            int eliminatedPairs, String status, Long winnerId, boolean reshuffled) {
    }

    public record BoardReshuffledEvent(String type, String eventId, long sequence, String matchId,
                                       Long actorId, long boardVersion) {
    }
}
