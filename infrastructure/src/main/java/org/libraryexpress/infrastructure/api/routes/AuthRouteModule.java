package org.libraryexpress.infrastructure.api.routes;

import static org.libraryexpress.infrastructure.api.enums.HttpVerb.GET;

import org.libraryexpress.infrastructure.api.controller.AuthController;
import org.libraryexpress.infrastructure.api.controller.JwksController;
import org.libraryexpress.infrastructure.api.routing.Router;

public class AuthRouteModule implements HttpRouteModule {

    private final JwksController jwksController;
    private final AuthController authController;

    public AuthRouteModule(AuthController authController, JwksController jwksController) {
        this.authController = authController;
        this.jwksController = jwksController;
    }

    @Override
    public void register(Router router) {
        router.register(GET, "/auth/login", authController::login);
        router.register(GET, "/.well-known/jwks.json", jwksController::publicKeys);
    }
}
