package com.tradex.auth.security;

import java.util.UUID;

public record UserPrincipal(UUID userId, String email, String username, String role) {
}
