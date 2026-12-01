package org.libraryexpress.infrastructure.api.routes;

import static org.libraryexpress.infrastructure.api.enums.HttpVerb.GET;
import static org.libraryexpress.infrastructure.api.enums.HttpVerb.POST;

import org.libraryexpress.infrastructure.api.controller.AuthController;
import org.libraryexpress.infrastructure.api.controller.JwksController;
import org.libraryexpress.infrastructure.api.guard.AuthenticationGuard;
import org.libraryexpress.infrastructure.api.routing.Router;

public class AuthRouteModule implements HttpRouteModule {

    private final JwksController jwksController;
    private final AuthController authController;
    private final AuthenticationGuard authenticationGuard;

    public AuthRouteModule(
            AuthController authController, JwksController jwksController, AuthenticationGuard authenticationGuard) {
        this.authController = authController;
        this.jwksController = jwksController;
        this.authenticationGuard = authenticationGuard;
    }

    @Override
    public void register(Router router) {
        router.registerPublic(POST, "/auth/login", authController::login);
        router.registerPublic(POST, "/auth/activate", authController::activate);
        router.registerPublic(POST, "/auth/refresh", authController::refresh);
        router.register(POST, "/auth/logout", authController::logout, authenticationGuard);
        router.registerPublic(GET, "/.well-known/jwks.json", jwksController::publicKeys);
    }
}
