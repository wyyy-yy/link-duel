package com.linkduel.match;

import com.linkduel.user.User;
import com.linkduel.user.UserRepository;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class SettlementServiceTest {
    @Test
    void rewardsWinnerWithoutChangingLoserAndSettlesOnlyOnce() {
        MatchRepository matchRepository = mock(MatchRepository.class);
        UserRepository userRepository = mock(UserRepository.class);
        LeaderboardService leaderboardService = mock(LeaderboardService.class);
        SettlementService service = new SettlementService(matchRepository, userRepository, leaderboardService);
        Match match = new Match("match-1", "room-1", 1L, 2L, 6);
        User winner = mock(User.class);

        when(matchRepository.findByIdForUpdate("match-1")).thenReturn(Optional.of(match));
        when(userRepository.findById(1L)).thenReturn(Optional.of(winner));
        when(winner.getRating()).thenReturn(100);

        SettlementService.SettlementResult first = service.settle("match-1", 1L, Map.of("1", 46, "2", 20));
        SettlementService.SettlementResult second = service.settle("match-1", 1L, Map.of("1", 46, "2", 20));

        assertEquals(1L, first.winnerId());
        assertEquals(2L, first.loserId());
        assertEquals(1, second.version());
        assertEquals(46, match.getPlayerAScore());
        assertEquals(20, match.getPlayerBScore());
        verify(winner).setRating(110);
        verify(userRepository, never()).findById(2L);
        verify(userRepository, times(1)).save(winner);
        verify(leaderboardService, times(1)).update(winner);
    }
}
