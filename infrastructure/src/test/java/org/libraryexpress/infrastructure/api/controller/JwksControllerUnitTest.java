package org.libraryexpress.infrastructure.api.controller;

import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.libraryexpress.infrastructure.UnitTest;
import org.libraryexpress.infrastructure.api.enums.HttpStatusCode;
import org.libraryexpress.infrastructure.api.routing.HttpContextRequest;
import org.libraryexpress.infrastructure.api.routing.HttpContextResponse;
import org.libraryexpress.infrastructure.security.jwt.JwtKeySet;
import org.libraryexpress.infrastructure.security.jwt.JwtKeySetLoader;

@UnitTest
@DisplayName("JwksController - Unit Test")
class JwksControllerUnitTest {

    @Test
    @DisplayName("Should answer 200 with the public key set and a cache header")
    void shouldPublishPublicKeys() throws Exception {
        JwtKeySet keySet = JwtKeySetLoader.load(null, "test");
        HttpContextRequest request = mock(HttpContextRequest.class);
        HttpContextResponse response = mock(HttpContextResponse.class);
        when(response.status(HttpStatusCode.SUCCESS)).thenReturn(response);

        new JwksController(keySet).publicKeys(request, response);

        verify(response).setHeader("Cache-Control", "public, max-age=300");
        verify(response).status(HttpStatusCode.SUCCESS);
        verify(response).json(eq(keySet.publicJwks()));
    }
}
