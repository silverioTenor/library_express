package org.libraryexpress.infrastructure.api.e2e;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.*;

import io.restassured.http.ContentType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.libraryexpress.infrastructure.E2ETest;

@E2ETest
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
@DisplayName("Authentication Endpoints - E2E Test")
class AuthE2ETest extends E2EBaseConfig {

    private static final String SETUP_TOKEN = "sad09w3k49rf04jfo3f80r2-30le43";
    private static String superAdminAccessToken;

    @Test
    @Order(1)
    @DisplayName("Should create the first super administrator when the setup token is valid")
    void shouldCreateSuperAdmin_whenSetupTokenIsValid() {
        String payload = """
                {
                    "name": "Super Administrator",
                    "email": "super.admin@test.com",
                    "password": "N0tCommon-LongPassword!2026"
                }
                """;

        given().contentType(ContentType.JSON)
                .header("X-Setup-Token", SETUP_TOKEN)
                .header("X-Trace-Id", "a2d91b3d-6f78-4ef3-b8d3-e273ae501111")
                .body(payload)
                .when()
                .post("/setup/super-admin")
                .then()
                .statusCode(201)
                .body("id", not(isEmptyOrNullString()));
    }

    @Test
    @Order(2)
    @DisplayName("Should reject super administrator setup when the setup token is missing")
    void shouldRejectSuperAdmin_whenSetupTokenIsMissing() {
        String payload = """
                {
                    "name": "Other Administrator",
                    "email": "other.admin@test.com",
                    "password": "N0tCommon-LongPassword!2026"
                }
                """;

        given().contentType(ContentType.JSON)
                .header("X-Trace-Id", "a2d91b3d-6f78-4ef3-b8d3-e273ae501112")
                .body(payload)
                .when()
                .post("/setup/super-admin")
                .then()
                .statusCode(401);
    }

    @Test
    @Order(3)
    @DisplayName("Should reject another super administrator after the first one exists")
    void shouldRejectSuperAdmin_whenSuperAdminAlreadyExists() {
        String payload = """
                {
                    "name": "Other Administrator",
                    "email": "other.admin@test.com",
                    "password": "N0tCommon-LongPassword!2026"
                }
                """;

        given().contentType(ContentType.JSON)
                .header("X-Setup-Token", SETUP_TOKEN)
                .header("X-Trace-Id", "a2d91b3d-6f78-4ef3-b8d3-e273ae501113")
                .body(payload)
                .when()
                .post("/setup/super-admin")
                .then()
                .statusCode(401);
    }

    @Test
    @Order(4)
    @DisplayName("Should reject duplicate login when an active session already exists")
    void shouldRejectLogin_whenActiveSessionAlreadyExists() {
        String payload = """
                {
                    "email": "super.admin@test.com",
                    "password": "N0tCommon-LongPassword!2026"
                }
                """;

        superAdminAccessToken = given().contentType(ContentType.JSON)
                .header("X-Trace-Id", "a2d91b3d-6f78-4ef3-b8d3-e273ae501114")
                .body(payload)
                .when()
                .post("/auth/login")
                .then()
                .statusCode(200)
                .body("accessToken", not(isEmptyOrNullString()))
                .body("refreshToken", not(isEmptyOrNullString()))
                .extract()
                .path("accessToken");

        given().contentType(ContentType.JSON)
                .header("X-Trace-Id", "a2d91b3d-6f78-4ef3-b8d3-e273ae501114")
                .body(payload)
                .when()
                .post("/auth/login")
                .then()
                .statusCode(422)
                .body("message", is("An active session already exists for this user"));
    }

    @Test
    @Order(5)
    @DisplayName("Should create and activate a user, then protect library routes with its role")
    void shouldCreateAndActivateAdmin_whenSuperAdminInvitesColleague() {
        String createPayload = """
                {
                    "name": "Invited Administrator",
                    "email": "invited.admin@test.com",
                    "role": "ADMIN"
                }
                """;

        given().contentType(ContentType.JSON)
                .header("Authorization", "")
                .body(createPayload)
                .when()
                .post("/users")
                .then()
                .statusCode(401);

        var creation = given().contentType(ContentType.JSON)
                .header("Authorization", "Bearer " + superAdminAccessToken)
                .body(createPayload)
                .when()
                .post("/users")
                .then()
                .statusCode(201)
                .header("Cache-Control", "no-store")
                .extract()
                .response();
        String userId = creation.path("id");
        String originalActivationToken = creation.path("activationToken");

        String reissuedToken = given().contentType(ContentType.JSON)
                .header("Authorization", "Bearer " + superAdminAccessToken)
                .when()
                .post("/users/{id}/activation-token", userId)
                .then()
                .statusCode(200)
                .header("Cache-Control", "no-store")
                .extract()
                .path("activationToken");

        String invalidActivationPayload = """
                {
                    "token": "%s",
                    "password": "N0tCommon-LongPassword!2026"
                }
                """.formatted(originalActivationToken);

        given().contentType(ContentType.JSON)
                .body(invalidActivationPayload)
                .when()
                .post("/auth/activate")
                .then()
                .statusCode(400);

        String activationPayload = """
                {
                    "token": "%s",
                    "password": "N0tCommon-LongPassword!2026"
                }
                """.formatted(reissuedToken);
        given().contentType(ContentType.JSON)
                .body(activationPayload)
                .when()
                .post("/auth/activate")
                .then()
                .statusCode(204);

        String loginPayload = """
                {
                    "email": "invited.admin@test.com",
                    "password": "N0tCommon-LongPassword!2026"
                }
                """;
        var adminTokens = given().contentType(ContentType.JSON)
                .body(loginPayload)
                .when()
                .post("/auth/login")
                .then()
                .statusCode(200)
                .extract()
                .response();
        String adminAccessToken = adminTokens.path("accessToken");
        String adminRefreshToken = adminTokens.path("refreshToken");

        given().header("Authorization", "").when().get("/books").then().statusCode(401);

        String forbiddenCreatePayload = """
                {
                    "name": "Another Administrator",
                    "email": "another.admin@test.com",
                    "role": "ADMIN"
                }
                """;
        given().contentType(ContentType.JSON)
                .header("Authorization", "Bearer " + adminAccessToken)
                .body(forbiddenCreatePayload)
                .when()
                .post("/users")
                .then()
                .statusCode(403);

        var refreshedTokens = given().contentType(ContentType.JSON)
                .body("{\"refreshToken\":\"%s\"}".formatted(adminRefreshToken))
                .when()
                .post("/auth/refresh")
                .then()
                .statusCode(200)
                .header("Cache-Control", "no-store")
                .extract()
                .response();
        String refreshedAccessToken = refreshedTokens.path("accessToken");
        String refreshedRefreshToken = refreshedTokens.path("refreshToken");

        given().header("Authorization", "Bearer " + refreshedAccessToken)
                .when()
                .post("/auth/logout")
                .then()
                .statusCode(204);

        given().header("Authorization", "Bearer " + refreshedAccessToken)
                .when()
                .get("/books")
                .then()
                .statusCode(401);

        given().contentType(ContentType.JSON)
                .body("{\"refreshToken\":\"%s\"}".formatted(refreshedRefreshToken))
                .when()
                .post("/auth/refresh")
                .then()
                .statusCode(401);
    }

    @Test
    @Order(6)
    @DisplayName("Should reject login with generic credentials error when password is wrong")
    void shouldRejectLogin_whenPasswordIsWrong() {
        String payload = """
                {
                    "email": "super.admin@test.com",
                    "password": "Wrong-Password!2026"
                }
                """;

        given().contentType(ContentType.JSON)
                .header("X-Trace-Id", "a2d91b3d-6f78-4ef3-b8d3-e273ae501115")
                .body(payload)
                .when()
                .post("/auth/login")
                .then()
                .statusCode(401)
                .body("message", is("Invalid credentials."));
    }

    @Test
    @Order(7)
    @DisplayName("Should reject login when account is unknown")
    void shouldRejectLogin_whenAccountIsUnknown() {
        String payload = """
                {
                    "email": "unknown@test.com",
                    "password": "N0tCommon-LongPassword!2026"
                }
                """;

        given().contentType(ContentType.JSON)
                .header("X-Trace-Id", "a2d91b3d-6f78-4ef3-b8d3-e273ae501116")
                .body(payload)
                .when()
                .post("/auth/login")
                .then()
                .statusCode(401)
                .body("message", is("Invalid credentials."));
    }

    @Test
    @Order(8)
    @DisplayName("Should reject login with validation error when payload is incomplete")
    void shouldRejectLogin_whenPayloadIsIncomplete() {
        String payload = """
                {
                    "email": ""
                }
                """;

        given().contentType(ContentType.JSON)
                .header("X-Trace-Id", "a2d91b3d-6f78-4ef3-b8d3-e273ae501117")
                .body(payload)
                .when()
                .post("/auth/login")
                .then()
                .statusCode(400);
    }

    @Test
    @Order(9)
    @DisplayName("Should expose the public JSON Web Key Set")
    void shouldExposeJwks_whenRouteIsRequested() {
        given().accept(ContentType.JSON)
                .when()
                .get("/.well-known/jwks.json")
                .then()
                .statusCode(200)
                .header("Cache-Control", "public, max-age=300")
                .body("keys", hasSize(greaterThanOrEqualTo(1)));
    }

    @Test
    @Order(10)
    @DisplayName("Should publish bearer authentication in the OpenAPI contract")
    void shouldDeclareBearerSecurity_whenOpenApiIsRequested() {
        given().accept(ContentType.JSON)
                .when()
                .get("/openapi.json")
                .then()
                .statusCode(200)
                .body("components.securitySchemes.bearerAuth.type", is("http"))
                .body("components.securitySchemes.bearerAuth.scheme", is("bearer"));
    }
}
