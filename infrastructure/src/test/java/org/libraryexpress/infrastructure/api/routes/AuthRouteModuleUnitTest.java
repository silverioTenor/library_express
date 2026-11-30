package org.libraryexpress.infrastructure.api.routes;

import static org.libraryexpress.infrastructure.api.enums.HttpVerb.GET;
import static org.libraryexpress.infrastructure.api.enums.HttpVerb.POST;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.libraryexpress.infrastructure.UnitTest;
import org.libraryexpress.infrastructure.api.controller.AuthController;
import org.libraryexpress.infrastructure.api.controller.JwksController;
import org.libraryexpress.infrastructure.api.routing.CustomHttpHandler;
import org.libraryexpress.infrastructure.api.routing.Router;

@UnitTest
@DisplayName("AuthRouteModule - Unit Test")
class AuthRouteModuleUnitTest {

    @Test
    @DisplayName("Should register the public JWKS route without guards")
    void shouldRegisterJwksRoute() {
        Router router = mock(Router.class);

        new AuthRouteModule(mock(AuthController.class), mock(JwksController.class)).register(router);

        verify(router).register(eq(GET), eq("/.well-known/jwks.json"), any(CustomHttpHandler.class));
    }

    @Test
    @DisplayName("Should register the public login and JWKS routes without guards")
    void shouldRegisterAuthRoutes() {
        Router router = mock(Router.class);

        new AuthRouteModule(mock(AuthController.class), mock(JwksController.class)).register(router);

        verify(router).register(eq(POST), eq("/auth/login"), any(CustomHttpHandler.class));
        verify(router).register(eq(GET), eq("/.well-known/jwks.json"), any(CustomHttpHandler.class));
    }
}
