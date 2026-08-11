package com.linkduel.match;

import com.linkduel.user.User;
import com.linkduel.user.UserRepository;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.util.Comparator;
import java.util.List;
import java.util.Set;

@Service
public class LeaderboardService {
    public static final String KEY = "leaderboard:rating";

    private final StringRedisTemplate redis;
    private final UserRepository userRepository;

    public LeaderboardService(StringRedisTemplate redis, UserRepository userRepository) {
        this.redis = redis;
        this.userRepository = userRepository;
    }

    public void update(User user) {
        redis.opsForZSet().add(KEY, String.valueOf(user.getId()), user.getRating());
    }

    public List<LeaderboardEntry> top(int limit) {
        int safeLimit = Math.max(1, Math.min(limit, 100));
        Set<String> ids = redis.opsForZSet().reverseRange(KEY, 0, safeLimit - 1);
        if (ids == null || ids.isEmpty()) return List.of();
        return ids.stream().map(Long::valueOf)
                .map(userRepository::findById)
                .flatMap(java.util.Optional::stream)
                .map(user -> new LeaderboardEntry(user.getId(), user.getDisplayName(), user.getEmail(), user.getRating()))
                .sorted(Comparator.comparingInt(LeaderboardEntry::rating).reversed())
                .toList();
    }

    public record LeaderboardEntry(Long userId, String displayName, String email, int rating) {
    }
}

