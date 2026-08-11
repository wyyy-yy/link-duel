package com.linkduel.game;

import com.linkduel.auth.AuthenticatedUser;
import com.linkduel.matchmaking.MatchmakingService;
import com.linkduel.room.RoomState;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/games")
public class GameController {
    private final GameService gameService;
    private final MatchmakingService matchmakingService;

    public GameController(GameService gameService, MatchmakingService matchmakingService) {
        this.gameService = gameService;
        this.matchmakingService = matchmakingService;
    }

    @GetMapping("/current/snapshot")
    public GameService.GameSnapshot current(@AuthenticationPrincipal AuthenticatedUser user) {
        AuthenticatedUser principal = requireUser(user);
        RoomState room = matchmakingService.current(principal.id());
        if (room == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Current room not found");
        return gameService.snapshot(room.matchId(), principal.id());
    }

    @PostMapping("/{matchId}/eliminate")
    public GameService.EliminationResponse eliminate(@AuthenticationPrincipal AuthenticatedUser user,
                                                      @PathVariable String matchId,
                                                      @Valid @RequestBody EliminationRequest request) {
        AuthenticatedUser principal = requireUser(user);
        return gameService.eliminate(matchId, principal.id(),
                new GameService.EliminationCommand(request.requestId(), request.boardVersion(),
                        request.first(), request.second()));
    }

    @PostMapping("/current/recover")
    public GameService.RecoveryResponse recover(@AuthenticationPrincipal AuthenticatedUser user) {
        AuthenticatedUser principal = requireUser(user);
        RoomState room = matchmakingService.current(principal.id());
        if (room == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Current room not found");
        return gameService.recoverIfStuck(room.matchId(), principal.id());
    }

    private AuthenticatedUser requireUser(AuthenticatedUser user) {
        if (user == null) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Not authenticated");
        return user;
    }

    public record EliminationRequest(@NotBlank String requestId, long boardVersion,
                                     @NotNull BoardPathFinder.Position first,
                                     @NotNull BoardPathFinder.Position second) {
    }
}
