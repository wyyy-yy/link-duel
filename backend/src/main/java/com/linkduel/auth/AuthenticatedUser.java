package com.linkduel.auth;

public record AuthenticatedUser(Long id, String email, String displayName, int rating) {
}

