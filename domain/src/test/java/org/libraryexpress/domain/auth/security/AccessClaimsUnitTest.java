package org.libraryexpress.domain.auth.security;

import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.libraryexpress.domain.UnitTest;
import org.libraryexpress.domain.user.enums.Role;

@UnitTest
@DisplayName("Access claims")
class AccessClaimsUnitTest {

    @Test
    @DisplayName("Should reject a missing user identifier")
    void shouldRejectNullUserId_whenCreatingClaims() {
        assertThrows(NullPointerException.class, () -> new AccessClaims(null, Role.ADMIN, UUID.randomUUID()));
    }

    @Test
    @DisplayName("Should reject a missing role")
    void shouldRejectNullRole_whenCreatingClaims() {
        assertThrows(NullPointerException.class, () -> new AccessClaims(UUID.randomUUID(), null, UUID.randomUUID()));
    }

    @Test
    @DisplayName("Should reject a missing session identifier")
    void shouldRejectNullSessionId_whenCreatingClaims() {
        assertThrows(NullPointerException.class, () -> new AccessClaims(UUID.randomUUID(), Role.ADMIN, null));
    }
}
