package org.libraryexpress.infrastructure.api.contract.openApi;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.parameters.RequestBody;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import org.libraryexpress.infrastructure.api.routing.HttpContextRequest;
import org.libraryexpress.infrastructure.api.routing.HttpContextResponse;

@Tag(name = "Authentication", description = "Login and token endpoints")
public interface JwksApiMapping {

    @Produces(MediaType.APPLICATION_JSON)
    @Operation(summary = "Public signing keys (JWKS)", requestBody = @RequestBody(content = @Content()))
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "JSON Web Key Set with the current and previous public keys")
    })
    void publicKeys(HttpContextRequest request, HttpContextResponse response) throws Exception;
}
