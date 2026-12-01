package org.libraryexpress.domain.user.enums;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.libraryexpress.domain.UnitTest;

@UnitTest
@DisplayName("Role creation hierarchy")
class RoleUnitTest {

    @Test
    @DisplayName("Should enforce the complete user-creation hierarchy matrix")
    void shouldEnforceCreationHierarchy_whenEvaluatingEveryRolePair() {
        boolean[][] expected = {
            {false, true, false, false},
            {false, false, true, true},
            {false, false, false, false},
            {false, false, false, false}
        };
        Role[] roles = Role.values();

        for (int creatorIndex = 0; creatorIndex < roles.length; creatorIndex++) {
            for (int targetIndex = 0; targetIndex < roles.length; targetIndex++) {
                assertEquals(expected[creatorIndex][targetIndex], roles[creatorIndex].canCreate(roles[targetIndex]));
            }
        }
    }

    @Test
    @DisplayName("Should enforce the role permission matrix")
    void shouldEnforcePermissions_whenCheckingEveryRoleAndPermission() {
        assertTrue(Role.SA.hasPermission(Permission.USER_CREATE));
        assertFalse(Role.SA.hasPermission(Permission.BOOK_READ));
        assertTrue(Role.ADMIN.hasPermission(Permission.BOOK_WRITE));
        assertTrue(Role.SUPERVISOR.hasPermission(Permission.LOAN_MANAGE));
        assertFalse(Role.SUPERVISOR.hasPermission(Permission.USER_UNLOCK));
        assertTrue(Role.OPERATOR.hasPermission(Permission.BOOK_READ));
        assertFalse(Role.OPERATOR.hasPermission(Permission.BOOK_WRITE));
        assertFalse(Role.OPERATOR.hasPermission(Permission.USER_CREATE));
    }
}
