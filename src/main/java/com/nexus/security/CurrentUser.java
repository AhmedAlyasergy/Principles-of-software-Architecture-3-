package com.nexus.security;

import java.util.Optional;

import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * Gives code the manager of the CURRENT request (read from that browser's session),
 * instead of one shared "current manager" for the whole server.
 */
public final class CurrentUser {

    private CurrentUser() {
    }

    public static Optional<NexusUser> get() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof NexusUser user) {
            return Optional.of(user);
        }
        return Optional.empty();
    }

    /** Branch of the current manager, or "" when nobody is logged in. */
    public static String section() {
        return get().map(NexusUser::getSection).orElse("");
    }

    /** Id of the current manager, or "anonymous". */
    public static String idOrAnonymous() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || auth instanceof AnonymousAuthenticationToken || !auth.isAuthenticated()) {
            return "anonymous";
        }
        return auth.getName();
    }
}
