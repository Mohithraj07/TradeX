package com.tradex.auth.security;

import com.tradex.common.exception.TradeXException;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.UUID;

public final class SecurityUtils {

    private SecurityUtils() {}

    public static UserPrincipal currentUser() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !(auth.getPrincipal() instanceof UserPrincipal principal)) {
            throw new TradeXException("Authentication required", HttpStatus.UNAUTHORIZED);
        }
        return principal;
    }

    public static UUID currentUserId() {
        return currentUser().userId();
    }
}
