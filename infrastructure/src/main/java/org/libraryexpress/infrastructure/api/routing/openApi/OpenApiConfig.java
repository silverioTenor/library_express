package org.libraryexpress.infrastructure.api.routing.openApi;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.info.Contact;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.info.License;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import io.swagger.v3.oas.annotations.servers.Server;

/**
 * Anchor class for global OpenAPI metadata (info, servers). Holds no endpoints — exists only so the swagger-jaxrs2
 * reader has a place to read top-level document metadata during the build-time scan.
 */
@OpenAPIDefinition(
        info =
                @Info(
                        title = "Library Express API",
                        version = "0.0.0-PLACEHOLDER",
                        description = "REST API for the Library Express book/customer/loan management system.",
                        contact =
                                @Contact(
                                        name = "GitHub - Library Express API",
                                        url = "https://github.com/silverioTenor/library_express--api"),
                        license = @License(name = "Licence MIT", url = "https://opensource.org/licenses/MIT")),
        servers = {
            @Server(url = "http://localhost:4000", description = "Local development server"),
            @Server(url = "https://api.jlibraryexpress.com", description = "production server")
        })
@SecurityScheme(name = "bearerAuth", type = SecuritySchemeType.HTTP, scheme = "bearer", bearerFormat = "JWT")
public final class OpenApiConfig {

    private OpenApiConfig() {}
}
