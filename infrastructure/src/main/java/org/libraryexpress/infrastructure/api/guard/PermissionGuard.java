package org.libraryexpress.infrastructure.api.guard;

import org.libraryexpress.application.auth.AuthContext;
import org.libraryexpress.domain.core.exception.PermissionDeniedException;
import org.libraryexpress.domain.user.enums.Permission;
import org.libraryexpress.infrastructure.api.routing.HttpContextRequest;

public final class PermissionGuard implements Guard {

    private final Permission permission;

    public PermissionGuard(Permission permission) {
        this.permission = permission;
    }

    @Override
    public void check(HttpContextRequest request) {
        if (!AuthContext.user().role().hasPermission(permission)) {
            throw new PermissionDeniedException();
        }
    }
}
