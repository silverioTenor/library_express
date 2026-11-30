package org.libraryexpress.infrastructure.api.controller;

import static org.libraryexpress.infrastructure.api.enums.HttpStatusCode.SUCCESS;

import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import org.libraryexpress.application.auth.dto.request.LoginDTO;
import org.libraryexpress.application.auth.dto.response.AuthTokenDTO;
import org.libraryexpress.application.auth.usecase.Login;
import org.libraryexpress.infrastructure.api.contract.openApi.AuthApiMapping;
import org.libraryexpress.infrastructure.api.routing.HttpContextRequest;
import org.libraryexpress.infrastructure.api.routing.HttpContextResponse;

@Path("/auth")
public final class AuthController implements AuthApiMapping {

    private final Login login;

    public AuthController(Login login) {
        this.login = login;
    }

    @POST
    @Path("/login")
    public void login(HttpContextRequest request, HttpContextResponse response) throws Exception {
        LoginDTO inputDto = request.parseBody(LoginDTO.class);
        AuthTokenDTO outputDto = login.execute(inputDto);

        response.setHeader("Cache-Control", "no-store");
        response.setHeader("Pragma", "no-cache");
        response.status(SUCCESS).json(outputDto);
    }
}
