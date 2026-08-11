package com.linkduel.user;

import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.security.crypto.password.PasswordEncoder;

@Configuration
@Order(1)
public class UserSeeder {

    @Bean
    CommandLineRunner seedUsers(UserRepository repository, PasswordEncoder encoder) {
        return args -> {
            seed(repository, encoder, "player_a@example.com", "Player A");
            seed(repository, encoder, "player_b@example.com", "Player B");
        };
    }

    private void seed(UserRepository repository, PasswordEncoder encoder, String email, String displayName) {
        if (repository.findByEmail(email).isPresent()) {
            return;
        }
        User user = new User();
        user.setEmail(email);
        user.setDisplayName(displayName);
        user.setPasswordHash(encoder.encode("Test123456!"));
        repository.save(user);
    }
}
