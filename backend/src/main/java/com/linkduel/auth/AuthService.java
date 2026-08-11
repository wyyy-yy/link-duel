package com.linkduel.auth;

import com.linkduel.user.User;
import com.linkduel.user.UserRepository;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.UUID;

@Service
public class AuthService {
    private static final Duration SESSION_TTL = Duration.ofHours(12);
    private static final String SESSION_PREFIX = "session:";

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final StringRedisTemplate redis;

    public AuthService(UserRepository userRepository, PasswordEncoder passwordEncoder, StringRedisTemplate redis) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.redis = redis;
    }

    public AuthResult authenticate(String email, String password) {
        User user = userRepository.findByEmail(email)
                .filter(candidate -> passwordEncoder.matches(password, candidate.getPasswordHash()))
                .orElse(null);
        if (user == null) {
            return null;
        }
        String token = UUID.randomUUID().toString();
        redis.opsForValue().set(sessionKey(token), String.valueOf(user.getId()), SESSION_TTL);
        return new AuthResult(token, toView(user));
    }

    public AuthenticatedUser resolve(String token) {
        if (token == null || token.isBlank()) {
            return null;
        }
        String userId = redis.opsForValue().get(sessionKey(token));
        if (userId == null) {
            return null;
        }
        return userRepository.findById(Long.valueOf(userId)).map(this::toPrincipal).orElse(null);
    }

    public void logout(String token) {
        if (token != null && !token.isBlank()) {
            redis.delete(sessionKey(token));
        }
    }

    public String sessionKey(String token) {
        return SESSION_PREFIX + token;
    }

    private AuthenticatedUser toPrincipal(User user) {
        return new AuthenticatedUser(user.getId(), user.getEmail(), user.getDisplayName(), user.getRating());
    }

    private AuthController.UserView toView(User user) {
        return new AuthController.UserView(user.getId(), user.getEmail(), user.getDisplayName(), user.getRating());
    }

    public record AuthResult(String token, AuthController.UserView user) {
    }
}

