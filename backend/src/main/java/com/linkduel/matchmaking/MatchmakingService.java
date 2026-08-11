package com.linkduel.matchmaking;

import com.linkduel.auth.AuthenticatedUser;
import com.linkduel.room.RoomService;
import com.linkduel.room.RoomState;
import com.linkduel.user.User;
import com.linkduel.user.UserRepository;
import com.linkduel.game.GameService;
import com.linkduel.match.SettlementService;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;

@Service
public class MatchmakingService {
    private static final String QUEUE_KEY = "match:queue";
    private static final String LOCK_KEY = "matchmaking:lock";
    private static final Duration LOCK_TTL = Duration.ofSeconds(5);
    private final StringRedisTemplate redis;
    private final RoomService roomService;
    private final UserRepository userRepository;
    private final GameService gameService;
    private final SettlementService settlementService;

    public MatchmakingService(StringRedisTemplate redis, RoomService roomService, UserRepository userRepository,
                              GameService gameService, SettlementService settlementService) {
        this.redis = redis;
        this.roomService = roomService;
        this.userRepository = userRepository;
        this.gameService = gameService;
        this.settlementService = settlementService;
    }

    public MatchmakingResult join(AuthenticatedUser user) {
        RoomState existing = roomService.findByUser(user.id());
        if (existing != null) {
            return new MatchmakingResult("MATCHED", existing);
        }
        return withLock(() -> {
            RoomState current = roomService.findByUser(user.id());
            if (current != null) {
                return new MatchmakingResult("MATCHED", current);
            }
            redis.opsForList().remove(QUEUE_KEY, 0, String.valueOf(user.id()));
            String opponentId;
            while ((opponentId = redis.opsForList().leftPop(QUEUE_KEY)) != null) {
                if (String.valueOf(user.id()).equals(opponentId)) {
                    continue;
                }
                Long id = Long.valueOf(opponentId);
                if (roomService.findByUser(id) != null) {
                    continue;
                }
                User opponent = userRepository.findById(id).orElse(null);
                if (opponent == null) {
                    continue;
                }
                RoomState room = new RoomState(
                        UUID.randomUUID().toString(),
                        UUID.randomUUID().toString(),
                        "PLAYING",
                        toPlayer(user),
                        new RoomState.PlayerState(opponent.getId(), opponent.getEmail(), opponent.getDisplayName(), opponent.getRating()),
                        Instant.now());
                gameService.create(room);
                settlementService.start(room, com.linkduel.game.BoardGenerator.BOARD_SIZE);
                roomService.save(room);
                return new MatchmakingResult("MATCHED", room);
            }
            redis.opsForList().rightPush(QUEUE_KEY, String.valueOf(user.id()));
            return new MatchmakingResult("WAITING", null);
        });
    }

    public void cancel(Long userId) {
        withLock(() -> {
            redis.opsForList().remove(QUEUE_KEY, 0, String.valueOf(userId));
            return null;
        });
    }

    public RoomState current(Long userId) {
        return roomService.findByUser(userId);
    }

    public void leave(Long userId) {
        redis.opsForList().remove(QUEUE_KEY, 0, String.valueOf(userId));
        roomService.leave(userId);
    }

    public RoomState room(Long userId, String roomId) {
        RoomState room = roomService.findById(roomId);
        if (room == null || (!room.playerA().id().equals(userId) && !room.playerB().id().equals(userId))) {
            return null;
        }
        return room;
    }

    private RoomState.PlayerState toPlayer(AuthenticatedUser user) {
        return new RoomState.PlayerState(user.id(), user.email(), user.displayName(), user.rating());
    }

    private <T> T withLock(Supplier<T> operation) {
        String lockToken = UUID.randomUUID().toString();
        long deadline = System.currentTimeMillis() + 4000;
        while (System.currentTimeMillis() < deadline) {
            Boolean acquired = redis.opsForValue().setIfAbsent(LOCK_KEY, lockToken, LOCK_TTL);
            if (Boolean.TRUE.equals(acquired)) {
                try {
                    return operation.get();
                } finally {
                    releaseLock(lockToken);
                }
            }
            try {
                Thread.sleep(40);
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException("Interrupted while waiting for matchmaking lock", exception);
            }
        }
        throw new IllegalStateException("Matchmaking is busy, please retry");
    }

    private void releaseLock(String lockToken) {
        DefaultRedisScript<Long> script = new DefaultRedisScript<>(
                "if redis.call('get', KEYS[1]) == ARGV[1] then return redis.call('del', KEYS[1]) else return 0 end",
                Long.class);
        redis.execute(script, List.of(LOCK_KEY), lockToken);
    }

    public record MatchmakingResult(String status, RoomState room) {
    }
}
