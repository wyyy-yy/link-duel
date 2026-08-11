package com.linkduel.match;

import com.linkduel.user.UserRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;

@Configuration
@Order(2)
public class LeaderboardSeeder {
    @Bean
    CommandLineRunner seedLeaderboard(UserRepository userRepository, LeaderboardService leaderboardService) {
        return args -> userRepository.findAll().forEach(leaderboardService::update);
    }
}
