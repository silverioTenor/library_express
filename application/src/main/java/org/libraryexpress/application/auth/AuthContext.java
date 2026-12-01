package org.libraryexpress.application.auth;

import org.libraryexpress.domain.core.exception.InvalidCredentialsException;

public final class AuthContext {

    private static final ThreadLocal<AuthUser> CURRENT_USER = new ThreadLocal<>();

    private AuthContext() {}

    public static void set(AuthUser user) {
        if (user == null) {
            throw new IllegalArgumentException("Authenticated user must not be null.");
        }
        CURRENT_USER.set(user);
    }

    public static void clear() {
        CURRENT_USER.remove();
    }

    public static AuthUser user() {
        AuthUser user = CURRENT_USER.get();
        if (user == null) {
            throw new InvalidCredentialsException();
        }
        return user;
    }
}
