package org.libraryexpress.infrastructure.api.contract.openApi;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.parameters.RequestBody;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import org.libraryexpress.application.user.dto.response.ActivationTokenDTO;
import org.libraryexpress.infrastructure.api.contract.ErrorResponse;
import org.libraryexpress.infrastructure.api.routing.HttpContextRequest;
import org.libraryexpress.infrastructure.api.routing.HttpContextResponse;

@Tag(name = "Users", description = "Internal user administration")
@SecurityRequirement(name = "bearerAuth")
@ApiResponses({
    @ApiResponse(
            responseCode = "401",
            description = "Missing or invalid access token",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
    @ApiResponse(
            responseCode = "403",
            description = "The user's role does not have the required permission",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
})
public interface UserApiMapping {

    @Schema(name = "CreateUserRequest")
    record CreateUserContract(
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED)
            String name,

            @Schema(requiredMode = Schema.RequiredMode.REQUIRED)
            String email,

            @Schema(requiredMode = Schema.RequiredMode.REQUIRED)
            String role) {}

    @Produces(MediaType.APPLICATION_JSON)
    @Consumes(MediaType.APPLICATION_JSON)
    @Operation(
            summary = "Create a user and issue an activation token",
            requestBody =
                    @RequestBody(
                            required = true,
                            content = @Content(schema = @Schema(implementation = CreateUserContract.class))))
    @ApiResponses({
        @ApiResponse(
                responseCode = "201",
                description = "User created",
                content = @Content(schema = @Schema(implementation = ActivationTokenDTO.class))),
        @ApiResponse(responseCode = "400", description = "Validation failure"),
        @ApiResponse(responseCode = "401", description = "Missing or invalid access token"),
        @ApiResponse(responseCode = "403", description = "Role cannot create this user"),
        @ApiResponse(responseCode = "409", description = "E-mail already exists")
    })
    void create(HttpContextRequest request, HttpContextResponse response) throws Exception;

    @Produces(MediaType.APPLICATION_JSON)
    @Operation(summary = "Reissue a user's activation token")
    @Parameter(name = "id", in = ParameterIn.PATH, required = true, description = "User UUID")
    @ApiResponses({
        @ApiResponse(
                responseCode = "200",
                description = "Activation token reissued",
                content = @Content(schema = @Schema(implementation = ActivationTokenDTO.class))),
        @ApiResponse(responseCode = "401", description = "Missing or invalid access token"),
        @ApiResponse(responseCode = "403", description = "Role cannot reissue this user's token"),
        @ApiResponse(responseCode = "404", description = "User not found"),
        @ApiResponse(responseCode = "422", description = "Blocked user must be unlocked first")
    })
    void reissueActivationToken(HttpContextRequest request, HttpContextResponse response) throws Exception;

    @Operation(summary = "Unlock a blocked user's account")
    @Parameter(name = "id", in = ParameterIn.PATH, required = true, description = "User UUID")
    @ApiResponses({
        @ApiResponse(responseCode = "204", description = "User unlocked"),
        @ApiResponse(responseCode = "401", description = "Missing or invalid access token"),
        @ApiResponse(responseCode = "403", description = "Role cannot unlock this user"),
        @ApiResponse(responseCode = "404", description = "User not found"),
        @ApiResponse(responseCode = "422", description = "User is not blocked")
    })
    void unlock(HttpContextRequest request, HttpContextResponse response) throws Exception;
}
