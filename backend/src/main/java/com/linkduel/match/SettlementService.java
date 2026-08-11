package com.linkduel.match;

import com.linkduel.room.RoomState;
import com.linkduel.user.User;
import com.linkduel.user.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;

@Service
public class SettlementService {
    private final MatchRepository matchRepository;
    private final UserRepository userRepository;
    private final LeaderboardService leaderboardService;

    public SettlementService(MatchRepository matchRepository, UserRepository userRepository,
                             LeaderboardService leaderboardService) {
        this.matchRepository = matchRepository;
        this.userRepository = userRepository;
        this.leaderboardService = leaderboardService;
    }

    @Transactional
    public void start(RoomState room, int boardSize) {
        if (matchRepository.existsById(room.matchId())) return;
        matchRepository.save(new Match(room.matchId(), room.roomId(), room.playerA().id(), room.playerB().id(), boardSize));
    }

    @Transactional
    public SettlementResult settle(String matchId, Long winnerId, Map<String, Integer> scores) {
        Match match = matchRepository.findByIdForUpdate(matchId).orElseThrow();
        if (!"RUNNING".equals(match.getStatus())) {
            return new SettlementResult(match.getWinnerId(), match.getLoserId(), match.getSettlementVersion());
        }
        Long loserId = match.getPlayerAId().equals(winnerId) ? match.getPlayerBId() : match.getPlayerAId();
        int playerAScore = scores.getOrDefault(String.valueOf(match.getPlayerAId()), 0);
        int playerBScore = scores.getOrDefault(String.valueOf(match.getPlayerBId()), 0);
        match.finish(winnerId, loserId, playerAScore, playerBScore);
        matchRepository.save(match);

        User winner = userRepository.findById(winnerId).orElseThrow();
        winner.setRating(winner.getRating() + 10);
        userRepository.save(winner);
        leaderboardService.update(winner);
        return new SettlementResult(winnerId, loserId, 1);
    }

    public record SettlementResult(Long winnerId, Long loserId, int version) {
    }
}
