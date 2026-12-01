package org.libraryexpress.infrastructure.api.contract.openApi;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.Parameters;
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
import org.libraryexpress.application.auth.dto.response.AuthTokenDTO;
import org.libraryexpress.infrastructure.api.contract.ErrorResponse;
import org.libraryexpress.infrastructure.api.routing.HttpContextRequest;
import org.libraryexpress.infrastructure.api.routing.HttpContextResponse;

@Tag(name = "Authentication", description = "Login and token endpoints")
public interface AuthApiMapping {

    @Schema(name = "LoginRequest")
    record LoginContract(
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED)
            String email,

            @Schema(requiredMode = Schema.RequiredMode.REQUIRED)
            String password) {}

    @Schema(name = "ActivateAccountRequest")
    record ActivateAccountContract(
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED)
            String token,

            @Schema(requiredMode = Schema.RequiredMode.REQUIRED)
            String password) {}

    @Schema(name = "RefreshRequest")
    record RefreshContract(
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED)
            String refreshToken) {}

    @Produces(MediaType.APPLICATION_JSON)
    @Consumes(MediaType.APPLICATION_JSON)
    @Operation(
            summary = "Log in with e-mail and password",
            requestBody =
                    @RequestBody(
                            required = true,
                            content =
                                    @Content(
                                            mediaType = MediaType.APPLICATION_JSON,
                                            schema = @Schema(implementation = LoginContract.class))))
    @Parameters({@Parameter(name = "X-Trace-Id", in = ParameterIn.HEADER)})
    @ApiResponses({
        @ApiResponse(
                responseCode = "200",
                description = "Access and refresh tokens issued",
                content = @Content(schema = @Schema(implementation = AuthTokenDTO.class))),
        @ApiResponse(
                responseCode = "400",
                description = "Validation failure",
                content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
        @ApiResponse(
                responseCode = "401",
                description = "Invalid credentials",
                content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
        @ApiResponse(
                responseCode = "422",
                description = "Duplicate session violation",
                content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
        @ApiResponse(
                responseCode = "503",
                description = "Password verification is saturated; retry shortly",
                content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
        @ApiResponse(
                responseCode = "500",
                description = "Internal Server Error",
                content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    void login(HttpContextRequest request, HttpContextResponse response) throws Exception;

    @Produces(MediaType.APPLICATION_JSON)
    @Consumes(MediaType.APPLICATION_JSON)
    @Operation(
            summary = "Activate an invited account",
            requestBody =
                    @RequestBody(
                            required = true,
                            content =
                                    @Content(
                                            mediaType = MediaType.APPLICATION_JSON,
                                            schema = @Schema(implementation = ActivateAccountContract.class))))
    @Parameters({@Parameter(name = "X-Trace-Id", in = ParameterIn.HEADER)})
    @ApiResponses({
        @ApiResponse(responseCode = "204", description = "Account activated"),
        @ApiResponse(
                responseCode = "400",
                description = "Invalid or expired activation token",
                content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    void activate(HttpContextRequest request, HttpContextResponse response) throws Exception;

    @Produces(MediaType.APPLICATION_JSON)
    @Consumes(MediaType.APPLICATION_JSON)
    @Operation(
            summary = "Refresh access and refresh tokens",
            requestBody =
                    @RequestBody(
                            required = true,
                            content =
                                    @Content(
                                            mediaType = MediaType.APPLICATION_JSON,
                                            schema = @Schema(implementation = RefreshContract.class))))
    @ApiResponses({
        @ApiResponse(
                responseCode = "200",
                description = "New token pair issued",
                content = @Content(schema = @Schema(implementation = AuthTokenDTO.class))),
        @ApiResponse(responseCode = "400", description = "Invalid request"),
        @ApiResponse(responseCode = "401", description = "Invalid refresh token")
    })
    void refresh(HttpContextRequest request, HttpContextResponse response) throws Exception;

    @Operation(summary = "Log out and revoke the current session")
    @SecurityRequirement(name = "bearerAuth")
    @ApiResponses({
        @ApiResponse(responseCode = "204", description = "Session revoked"),
        @ApiResponse(responseCode = "401", description = "Missing or invalid access token")
    })
    void logout(HttpContextRequest request, HttpContextResponse response) throws Exception;
}
