package org.libraryexpress.infrastructure.api.controller;

import static org.libraryexpress.infrastructure.api.enums.HttpStatusCode.SUCCESS;

import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import org.libraryexpress.application.auth.dto.request.ActivateAccountDTO;
import org.libraryexpress.application.auth.dto.request.LoginDTO;
import org.libraryexpress.application.auth.dto.request.RefreshDTO;
import org.libraryexpress.application.auth.dto.response.AuthTokenDTO;
import org.libraryexpress.application.auth.usecase.ActivateAccount;
import org.libraryexpress.application.auth.usecase.Login;
import org.libraryexpress.application.auth.usecase.Logout;
import org.libraryexpress.application.auth.usecase.Refresh;
import org.libraryexpress.infrastructure.api.contract.openApi.AuthApiMapping;
import org.libraryexpress.infrastructure.api.routing.HttpContextRequest;
import org.libraryexpress.infrastructure.api.routing.HttpContextResponse;

@Path("/auth")
public final class AuthController implements AuthApiMapping {

    private final Login login;
    private final ActivateAccount activateAccount;
    private final Refresh refresh;
    private final Logout logout;

    public AuthController(Login login, ActivateAccount activateAccount, Refresh refresh, Logout logout) {
        this.login = login;
        this.activateAccount = activateAccount;
        this.refresh = refresh;
        this.logout = logout;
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

    @POST
    @Path("/activate")
    public void activate(HttpContextRequest request, HttpContextResponse response) throws Exception {
        ActivateAccountDTO inputDto = request.parseBody(ActivateAccountDTO.class);
        activateAccount.execute(inputDto);

        response.setHeader("Cache-Control", "no-store");
        response.setHeader("Pragma", "no-cache");
        response.status(org.libraryexpress.infrastructure.api.enums.HttpStatusCode.NO_CONTENT)
                .sendEmpty();
    }

    @POST
    @Path("/refresh")
    public void refresh(HttpContextRequest request, HttpContextResponse response) throws Exception {
        RefreshDTO inputDto = request.parseBody(RefreshDTO.class);
        AuthTokenDTO outputDto = refresh.execute(inputDto);

        response.setHeader("Cache-Control", "no-store");
        response.setHeader("Pragma", "no-cache");
        response.status(SUCCESS).json(outputDto);
    }

    @POST
    @Path("/logout")
    public void logout(HttpContextRequest request, HttpContextResponse response) throws Exception {
        logout.execute();

        response.status(org.libraryexpress.infrastructure.api.enums.HttpStatusCode.NO_CONTENT)
                .sendEmpty();
    }
}
