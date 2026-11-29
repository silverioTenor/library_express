package org.libraryexpress.infrastructure.api.routes;

import static org.libraryexpress.infrastructure.api.enums.HttpVerb.GET;

import org.libraryexpress.infrastructure.api.controller.JwksController;
import org.libraryexpress.infrastructure.api.routing.Router;

public class AuthRouteModule implements HttpRouteModule {

    private final JwksController jwksController;

    public AuthRouteModule(JwksController jwksController) {
        this.jwksController = jwksController;
    }

    @Override
    public void register(Router router) {
        router.register(GET, "/.well-known/jwks.json", jwksController::publicKeys);
    }
}
