package com.linkduel.matchmaking;

import com.linkduel.auth.AuthenticatedUser;
import com.linkduel.room.RoomState;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.Map;
import java.util.Collections;

@RestController
@RequestMapping("/api")
public class MatchmakingController {
    private final MatchmakingService matchmakingService;

    public MatchmakingController(MatchmakingService matchmakingService) {
        this.matchmakingService = matchmakingService;
    }

    @PostMapping("/matchmaking/join")
    public MatchmakingService.MatchmakingResult join(@AuthenticationPrincipal AuthenticatedUser user) {
        return matchmakingService.join(requireUser(user));
    }

    @PostMapping("/matchmaking/cancel")
    public Map<String, String> cancel(@AuthenticationPrincipal AuthenticatedUser user) {
        matchmakingService.cancel(requireUser(user).id());
        return Map.of("status", "CANCELLED");
    }

    @GetMapping("/rooms/current")
    public Map<String, Object> current(@AuthenticationPrincipal AuthenticatedUser user) {
        RoomState room = matchmakingService.current(requireUser(user).id());
        return Collections.singletonMap("room", room);
    }

    @GetMapping("/rooms/{roomId}")
    public RoomState room(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable String roomId) {
        RoomState room = matchmakingService.room(requireUser(user).id(), roomId);
        if (room == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Room not found");
        }
        return room;
    }

    @PostMapping("/rooms/current/leave")
    public Map<String, String> leave(@AuthenticationPrincipal AuthenticatedUser user) {
        matchmakingService.leave(requireUser(user).id());
        return Map.of("status", "LEFT");
    }

    private AuthenticatedUser requireUser(AuthenticatedUser user) {
        if (user == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Not authenticated");
        }
        return user;
    }
}
