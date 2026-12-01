package org.libraryexpress.application.auth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.libraryexpress.application.UnitTest;
import org.libraryexpress.domain.core.exception.InvalidCredentialsException;
import org.libraryexpress.domain.user.enums.Role;

@UnitTest
@DisplayName("AuthContext")
class AuthContextTest {

    @AfterEach
    void clearContext() {
        AuthContext.clear();
    }

    @Test
    @DisplayName("Should return the current authenticated user")
    void shouldReturnUser_whenContextIsSet() {
        AuthUser user = new AuthUser(UUID.randomUUID(), "Admin", "admin@example.com", Role.ADMIN, UUID.randomUUID());

        AuthContext.set(user);

        assertEquals(user, AuthContext.user());
    }

    @Test
    @DisplayName("Should reject access when the context has no authenticated user")
    void shouldThrowInvalidCredentials_whenContextIsEmpty() {
        AuthContext.clear();

        assertThrows(InvalidCredentialsException.class, AuthContext::user);
    }

    @Test
    @DisplayName("Should remove the current authenticated user when cleared")
    void shouldClearUser_whenClearIsCalled() {
        AuthContext.set(new AuthUser(UUID.randomUUID(), "Admin", "admin@example.com", Role.ADMIN, UUID.randomUUID()));

        AuthContext.clear();

        assertThrows(InvalidCredentialsException.class, AuthContext::user);
    }
}
