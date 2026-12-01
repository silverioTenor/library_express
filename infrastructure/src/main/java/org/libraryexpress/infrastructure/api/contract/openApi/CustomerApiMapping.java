package org.libraryexpress.infrastructure.api.contract.openApi;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.Parameters;
import io.swagger.v3.oas.annotations.StringToClassMapItem;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.parameters.RequestBody;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.MediaType;
import org.libraryexpress.domain.core.dto.OutputPaginationDto;
import org.libraryexpress.infrastructure.api.contract.ErrorResponse;
import org.libraryexpress.infrastructure.api.routing.HttpContextRequest;
import org.libraryexpress.infrastructure.api.routing.HttpContextResponse;

@Tag(name = "Customers", description = "Customer management endpoints")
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
public interface CustomerApiMapping {

    @Schema(name = "CreateCustomerRequest")
    record CreateCustomerContract(
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED)
            String name,

            @Schema(requiredMode = Schema.RequiredMode.REQUIRED)
            String email) {}

    @Produces(MediaType.APPLICATION_JSON)
    @Consumes(MediaType.APPLICATION_JSON)
    @Operation(
            summary = "Create a customer",
            requestBody =
                    @RequestBody(
                            required = true,
                            content =
                                    @Content(
                                            mediaType = MediaType.APPLICATION_JSON,
                                            schema = @Schema(implementation = CreateCustomerContract.class))))
    @Parameters({@Parameter(name = "X-Trace-Id", in = ParameterIn.HEADER)})
    @ApiResponses({
        @ApiResponse(responseCode = "201", description = "Customer created"),
        @ApiResponse(
                responseCode = "400",
                description = "Validation failure",
                content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
        @ApiResponse(
                responseCode = "409",
                description = "Duplicate email",
                content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
        @ApiResponse(
                responseCode = "500",
                description = "Internal Server Error",
                content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    void create(HttpContextRequest request, HttpContextResponse response) throws Exception;

    @Consumes(MediaType.APPLICATION_JSON)
    @Operation(
            summary = "Update a customer's email",
            requestBody =
                    @RequestBody(
                            content =
                                    @Content(
                                            mediaType = MediaType.APPLICATION_JSON,
                                            schema =
                                                    @Schema(
                                                            type = "object",
                                                            requiredProperties = {"email"},
                                                            properties =
                                                                    @StringToClassMapItem(
                                                                            key = "email",
                                                                            value = String.class)))))
    @Parameters({
        @Parameter(name = "id", in = ParameterIn.PATH, required = true),
        @Parameter(name = "X-Trace-Id", in = ParameterIn.HEADER)
    })
    @ApiResponses({
        @ApiResponse(responseCode = "204", description = "Email updated"),
        @ApiResponse(
                responseCode = "404",
                description = "Customer not found",
                content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
        @ApiResponse(
                responseCode = "409",
                description = "Email already in use by another customer",
                content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    void updateEmail(HttpContextRequest request, HttpContextResponse response) throws Exception;

    @Produces(MediaType.APPLICATION_JSON)
    @Operation(summary = "Search customers (paginated)", requestBody = @RequestBody(content = @Content()))
    @Parameters({@Parameter(name = "id", in = ParameterIn.QUERY), @Parameter(name = "email", in = ParameterIn.QUERY)})
    @ApiResponses({
        @ApiResponse(
                responseCode = "200",
                description = "Paginated list of customers",
                content = @Content(schema = @Schema(implementation = OutputPaginationDto.class))),
        @ApiResponse(
                responseCode = "404",
                description = "Customer not found",
                content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    void search(HttpContextRequest request, HttpContextResponse response) throws Exception;
}
