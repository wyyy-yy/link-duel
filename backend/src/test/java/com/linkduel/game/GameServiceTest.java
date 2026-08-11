package com.linkduel.game;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.linkduel.match.MatchRepository;
import com.linkduel.match.Match;
import com.linkduel.match.SettlementService;
import com.linkduel.room.RoomState;
import com.linkduel.websocket.GameWebSocketHandler;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Function;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.doAnswer;

class GameServiceTest {
    @Test
    void createsEqualButIndependentPlayerBoardsAndReportsProgress() throws Exception {
        StringRedisTemplate redis = mock(StringRedisTemplate.class);
        @SuppressWarnings("unchecked")
        ValueOperations<String, String> values = mock(ValueOperations.class);
        when(redis.opsForValue()).thenReturn(values);
        MatchRepository matchRepository = mock(MatchRepository.class);
        when(matchRepository.findById("match-1")).thenReturn(Optional.empty());
        ObjectMapper objectMapper = new ObjectMapper().findAndRegisterModules();
        GameService service = new GameService(redis, objectMapper, new BoardGenerator(),
                mock(GameWebSocketHandler.class), mock(SettlementService.class), matchRepository);
        RoomState room = new RoomState("room-1", "match-1", "PLAYING",
                new RoomState.PlayerState(1L, "a@example.com", "A", 0),
                new RoomState.PlayerState(2L, "b@example.com", "B", 0), Instant.now());

        service.create(room);

        ArgumentCaptor<String> jsonCaptor = ArgumentCaptor.forClass(String.class);
        verify(values).set(eq("game:match-1:state"), jsonCaptor.capture(), any(Duration.class));
        String stateJson = jsonCaptor.getValue();
        GameState state = objectMapper.readValue(stateJson, GameState.class);
        assertEquals(state.playerBoards().get("1"), state.playerBoards().get("2"));
        assertNotSame(state.playerBoards().get("1"), state.playerBoards().get("2"));
        state.playerBoards().get("1").set(0, "");
        assertEquals(36, state.playerBoards().get("2").stream().filter(value -> !value.isBlank()).count());

        when(values.get("game:match-1:state")).thenReturn(stateJson);
        GameService.GameSnapshot playerA = service.snapshot("match-1", 1L);
        GameService.GameSnapshot playerB = service.snapshot("match-1", 2L);
        assertEquals(18, playerA.totalPairs());
        assertEquals(0, playerA.eliminatedPairs());
        assertEquals(0, playerA.opponentEliminatedPairs());
        assertEquals(playerA.board(), playerB.board());
        assertNotSame(playerA.board(), playerB.board());
    }

    @Test
    void finalEliminationChangesOnlyActorBoardAndAppliesWinnerBonus() throws Exception {
        StringRedisTemplate redis = mock(StringRedisTemplate.class);
        @SuppressWarnings("unchecked")
        ValueOperations<String, String> values = mock(ValueOperations.class);
        when(redis.opsForValue()).thenReturn(values);
        when(values.setIfAbsent(anyString(), anyString(), any(Duration.class))).thenReturn(true);
        ObjectMapper objectMapper = new ObjectMapper().findAndRegisterModules();
        List<String> playerA = new ArrayList<>(java.util.Collections.nCopies(36, ""));
        List<String> playerB = new ArrayList<>(java.util.Collections.nCopies(36, ""));
        playerA.set(0, "A");
        playerA.set(1, "A");
        playerB.set(0, "A");
        playerB.set(1, "A");
        Map<String, List<String>> boards = new HashMap<>();
        boards.put("1", playerA);
        boards.put("2", playerB);
        GameState initial = new GameState("match-1", "room-1", 6, new ArrayList<>(playerA), boards,
                Map.of("1", 0, "2", 0), Map.of("1", 0L, "2", 0L), "PLAYING", 0, Instant.now());
        AtomicReference<String> stateJson = new AtomicReference<>(objectMapper.writeValueAsString(initial));
        when(values.get(anyString())).thenAnswer(invocation -> {
            String key = invocation.getArgument(0);
            return "game:match-1:state".equals(key) ? stateJson.get() : null;
        });
        doAnswer(invocation -> {
            String key = invocation.getArgument(0);
            if ("game:match-1:state".equals(key)) stateJson.set(invocation.getArgument(1));
            return null;
        }).when(values).set(anyString(), anyString(), any(Duration.class));

        MatchRepository matchRepository = mock(MatchRepository.class);
        Match finishedMatch = new Match("match-1", "room-1", 1L, 2L, 6);
        finishedMatch.finish(1L, 2L, 12, 0);
        when(matchRepository.findById("match-1")).thenReturn(Optional.of(finishedMatch));
        SettlementService settlementService = mock(SettlementService.class);
        GameWebSocketHandler webSocketHandler = mock(GameWebSocketHandler.class);
        GameService service = new GameService(redis, objectMapper, new BoardGenerator(), webSocketHandler,
                settlementService, matchRepository);

        GameService.EliminationResponse response = service.eliminate("match-1", 1L,
                new GameService.EliminationCommand("request-1", 0,
                        new BoardPathFinder.Position(0, 0), new BoardPathFinder.Position(0, 1)));

        assertEquals("FINISHED", response.snapshot().status());
        assertEquals(12, response.snapshot().score());
        assertEquals(0, response.snapshot().remaining());
        assertEquals(18, response.snapshot().eliminatedPairs());
        assertEquals(1L, response.snapshot().winnerId());
        GameState saved = objectMapper.readValue(stateJson.get(), GameState.class);
        assertEquals("", saved.playerBoards().get("1").get(0));
        assertEquals("A", saved.playerBoards().get("2").get(0));
        assertEquals(0L, saved.boardVersions().get("2"));
        verify(settlementService).settle("match-1", 1L, Map.of("1", 12, "2", 0));
        verify(webSocketHandler).sendToUsers(any(), anyString());
    }

    @Test
    void recoversOnlyTheStuckPlayersBoardWithoutChangingProgressOrScore() throws Exception {
        StringRedisTemplate redis = mock(StringRedisTemplate.class);
        @SuppressWarnings("unchecked")
        ValueOperations<String, String> values = mock(ValueOperations.class);
        when(redis.opsForValue()).thenReturn(values);
        when(values.setIfAbsent(anyString(), anyString(), any(Duration.class))).thenReturn(true);
        ObjectMapper objectMapper = new ObjectMapper().findAndRegisterModules();
        List<String> deadlocked = BoardAnalyzerTest.deadlockedPartialBoard();
        Map<String, List<String>> boards = new HashMap<>();
        boards.put("1", new ArrayList<>(deadlocked));
        boards.put("2", new ArrayList<>(deadlocked));
        GameState initial = new GameState("match-2", "room-2", 6, new ArrayList<>(deadlocked), boards,
                Map.of("1", 8, "2", 8), Map.of("1", 4L, "2", 4L), "PLAYING", 8, Instant.now());
        AtomicReference<String> stateJson = new AtomicReference<>(objectMapper.writeValueAsString(initial));
        when(values.get(anyString())).thenAnswer(invocation -> {
            String key = invocation.getArgument(0);
            return "game:match-2:state".equals(key) ? stateJson.get() : null;
        });
        doAnswer(invocation -> {
            if ("game:match-2:state".equals(invocation.getArgument(0))) {
                stateJson.set(invocation.getArgument(1));
            }
            return null;
        }).when(values).set(anyString(), anyString(), any(Duration.class));
        MatchRepository matchRepository = mock(MatchRepository.class);
        when(matchRepository.findById("match-2")).thenReturn(Optional.empty());
        GameWebSocketHandler webSocketHandler = mock(GameWebSocketHandler.class);
        GameService service = new GameService(redis, objectMapper, new BoardGenerator(new java.util.Random(3), 0),
                webSocketHandler, mock(SettlementService.class), matchRepository);

        GameService.RecoveryResponse first = service.recoverIfStuck("match-2", 1L);
        GameService.RecoveryResponse second = service.recoverIfStuck("match-2", 1L);

        assertEquals(true, first.reshuffled());
        assertEquals(false, second.reshuffled());
        assertEquals(8, first.snapshot().score());
        assertEquals(28, first.snapshot().remaining());
        assertEquals(4, first.snapshot().eliminatedPairs());
        GameState saved = objectMapper.readValue(stateJson.get(), GameState.class);
        assertEquals(frequencies(deadlocked), frequencies(saved.playerBoards().get("1")));
        assertTrue(BoardAnalyzer.isFullySolvable(saved.playerBoards().get("1"), 6));
        assertEquals(deadlocked, saved.playerBoards().get("2"));
        assertEquals(5L, saved.boardVersions().get("1"));
        assertEquals(4L, saved.boardVersions().get("2"));
        assertEquals(8, saved.scores().get("1"));
        assertEquals(9, saved.sequence());
        verify(webSocketHandler).sendToUsers(eq(List.of(1L)), contains("\"type\":\"BOARD_RESHUFFLED\""));
    }

    private static Map<String, Long> frequencies(List<String> board) {
        return board.stream().collect(Collectors.groupingBy(Function.identity(), Collectors.counting()));
    }
}
