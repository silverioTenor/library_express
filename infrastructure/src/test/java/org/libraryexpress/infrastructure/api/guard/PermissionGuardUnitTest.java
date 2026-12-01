package org.libraryexpress.infrastructure.api.guard;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;

import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.libraryexpress.application.auth.AuthContext;
import org.libraryexpress.application.auth.AuthUser;
import org.libraryexpress.domain.core.exception.PermissionDeniedException;
import org.libraryexpress.domain.user.enums.Permission;
import org.libraryexpress.domain.user.enums.Role;
import org.libraryexpress.infrastructure.UnitTest;

@UnitTest
@DisplayName("PermissionGuard")
class PermissionGuardUnitTest {

    @AfterEach
    void clearContext() {
        AuthContext.clear();
    }

    @Test
    @DisplayName("Should reject a user whose role does not hold the required permission")
    void shouldThrowPermissionDenied_whenPermissionIsMissing() {
        AuthContext.set(new AuthUser(UUID.randomUUID(), "Super admin", "sa@example.com", Role.SA, UUID.randomUUID()));
        PermissionGuard guard = new PermissionGuard(Permission.BOOK_READ);

        assertThrows(PermissionDeniedException.class, () -> guard.check(mock()));
    }

    @Test
    @DisplayName("Should allow a user whose role holds the required permission")
    void shouldAllowRequest_whenPermissionIsGranted() {
        AuthContext.set(
                new AuthUser(UUID.randomUUID(), "Operator", "operator@example.com", Role.OPERATOR, UUID.randomUUID()));
        PermissionGuard guard = new PermissionGuard(Permission.BOOK_READ);

        guard.check(mock());
    }
}
