package org.libraryexpress.infrastructure.api.routes;

import static org.libraryexpress.infrastructure.api.enums.HttpVerb.POST;

import org.libraryexpress.domain.user.enums.Permission;
import org.libraryexpress.infrastructure.api.controller.UserController;
import org.libraryexpress.infrastructure.api.guard.AuthenticationGuard;
import org.libraryexpress.infrastructure.api.guard.PermissionGuard;
import org.libraryexpress.infrastructure.api.routing.Router;

public final class UserRouteModule implements HttpRouteModule {

    private final UserController controller;
    private final AuthenticationGuard authenticationGuard;

    public UserRouteModule(UserController controller, AuthenticationGuard authenticationGuard) {
        this.controller = controller;
        this.authenticationGuard = authenticationGuard;
    }

    @Override
    public void register(Router router) {
        router.register(
                POST, "/users", controller::create, authenticationGuard, new PermissionGuard(Permission.USER_CREATE));
        router.register(
                POST,
                "/users/{id}/activation-token",
                controller::reissueActivationToken,
                authenticationGuard,
                new PermissionGuard(Permission.USER_REISSUE_TOKEN));
        router.register(
                POST,
                "/users/{id}/unlock",
                controller::unlock,
                authenticationGuard,
                new PermissionGuard(Permission.USER_UNLOCK));
    }
}
