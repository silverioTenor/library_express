package org.libraryexpress.infrastructure.api.controller;

import static org.libraryexpress.infrastructure.api.enums.HttpStatusCode.SUCCESS;

import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import org.libraryexpress.infrastructure.api.contract.openApi.JwksApiMapping;
import org.libraryexpress.infrastructure.api.routing.HttpContextRequest;
import org.libraryexpress.infrastructure.api.routing.HttpContextResponse;
import org.libraryexpress.infrastructure.security.jwt.JwtKeySet;

/** Technical endpoint: publishes the public keys. No business rule, so it does not go through a use case. */
@Path("/.well-known")
public class JwksController implements JwksApiMapping {

    private static final String CACHE_CONTROL = "public, max-age=300";

    private final JwtKeySet keySet;

    public JwksController(JwtKeySet keySet) {
        this.keySet = keySet;
    }

    @GET
    @Path("/jwks.json")
    public void publicKeys(HttpContextRequest request, HttpContextResponse response) throws Exception {
        response.setHeader("Cache-Control", CACHE_CONTROL);
        response.status(SUCCESS).json(keySet.publicJwks());
    }
}
