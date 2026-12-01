package org.libraryexpress.infrastructure.api.controller;

import static org.libraryexpress.infrastructure.api.enums.HttpStatusCode.CREATED;
import static org.libraryexpress.infrastructure.api.enums.HttpStatusCode.SUCCESS;

import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import java.util.UUID;
import org.libraryexpress.application.user.dto.request.CreateUserDTO;
import org.libraryexpress.application.user.dto.response.ActivationTokenDTO;
import org.libraryexpress.application.user.usecase.CreateUser;
import org.libraryexpress.application.user.usecase.ReissueActivationToken;
import org.libraryexpress.application.user.usecase.UnlockUser;
import org.libraryexpress.domain.core.exception.InvalidArgumentException;
import org.libraryexpress.infrastructure.api.contract.openApi.UserApiMapping;
import org.libraryexpress.infrastructure.api.routing.HttpContextRequest;
import org.libraryexpress.infrastructure.api.routing.HttpContextResponse;

@Path("/users")
public final class UserController implements UserApiMapping {

    private final CreateUser createUser;
    private final ReissueActivationToken reissueActivationToken;
    private final UnlockUser unlockUser;

    public UserController(CreateUser createUser, ReissueActivationToken reissueActivationToken, UnlockUser unlockUser) {
        this.createUser = createUser;
        this.reissueActivationToken = reissueActivationToken;
        this.unlockUser = unlockUser;
    }

    @Override
    @POST
    public void create(HttpContextRequest request, HttpContextResponse response) throws Exception {
        CreateUserDTO input = request.parseBody(CreateUserDTO.class);
        ActivationTokenDTO output = createUser.execute(input);

        setNoStoreHeaders(response);
        response.status(CREATED).json(output);
    }

    @Override
    @POST
    @Path("/{id}/activation-token")
    public void reissueActivationToken(HttpContextRequest request, HttpContextResponse response) throws Exception {
        UUID userId = parseUserId(request.getRouteParam("id"));
        ActivationTokenDTO output = reissueActivationToken.execute(userId);

        setNoStoreHeaders(response);
        response.status(SUCCESS).json(output);
    }

    @Override
    @POST
    @Path("/{id}/unlock")
    public void unlock(HttpContextRequest request, HttpContextResponse response) throws Exception {
        unlockUser.execute(parseUserId(request.getRouteParam("id")));
        response.status(org.libraryexpress.infrastructure.api.enums.HttpStatusCode.NO_CONTENT)
                .sendEmpty();
    }

    private static UUID parseUserId(String value) {
        try {
            return UUID.fromString(value);
        } catch (IllegalArgumentException exception) {
            throw new InvalidArgumentException("User id must be a UUID.");
        }
    }

    private static void setNoStoreHeaders(HttpContextResponse response) {
        response.setHeader("Cache-Control", "no-store");
        response.setHeader("Pragma", "no-cache");
    }
}
