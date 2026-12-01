package org.libraryexpress.domain.user.enums;

import java.util.Set;

public enum Role {
    SA(Set.of(Permission.USER_CREATE, Permission.USER_REISSUE_TOKEN, Permission.USER_UNLOCK)),
    ADMIN(Set.of(
            Permission.USER_CREATE,
            Permission.USER_REISSUE_TOKEN,
            Permission.USER_UNLOCK,
            Permission.BOOK_READ,
            Permission.BOOK_WRITE,
            Permission.CUSTOMER_MANAGE,
            Permission.LOAN_MANAGE)),
    SUPERVISOR(Set.of(Permission.BOOK_READ, Permission.BOOK_WRITE, Permission.CUSTOMER_MANAGE, Permission.LOAN_MANAGE)),
    OPERATOR(Set.of(Permission.BOOK_READ, Permission.CUSTOMER_MANAGE, Permission.LOAN_MANAGE));

    private final Set<Permission> permissions;

    Role(Set<Permission> permissions) {
        this.permissions = permissions;
    }

    public boolean hasPermission(Permission permission) {
        return permissions.contains(permission);
    }

    /** SA creates ADMIN; ADMIN creates SUPERVISOR and OPERATOR; nobody else creates anyone. */
    public boolean canCreate(Role target) {
        return switch (this) {
            case SA -> target == ADMIN;
            case ADMIN -> target == SUPERVISOR || target == OPERATOR;
            case SUPERVISOR, OPERATOR -> false;
        };
    }
}
