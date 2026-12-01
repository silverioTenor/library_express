package org.libraryexpress.infrastructure.api.e2e;

import io.restassured.RestAssured;
import io.restassured.builder.RequestSpecBuilder;
import io.restassured.http.ContentType;
import io.restassured.specification.RequestSpecification;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.libraryexpress.domain.core.logging.CustomLogger;
import org.libraryexpress.domain.core.logging.CustomLoggerFactory;
import org.libraryexpress.infrastructure.config.AppBootstrapper;
import org.libraryexpress.infrastructure.config.logging.Slf4jLoggerAdapter;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * Baseline Architectural E2E Test class. Orchestrates Testcontainers PostgreSQL lifecycles alongside our official
 * AppBootstrapper lifecycles.
 */
public abstract class E2EBaseConfig {

    protected static final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17-alpine");
    private static final String SETUP_TOKEN = "sad09w3k49rf04jfo3f80r2-30le43";
    protected static String accessToken;

    private static final AtomicBoolean serverStarted = new AtomicBoolean(false);

    private static final CustomLogger LOG;

    static {
        CustomLoggerFactory.initialize(Slf4jLoggerAdapter::new);
        LOG = CustomLoggerFactory.getLogger(E2EBaseConfig.class);
    }

    @BeforeAll
    static void setup() {
        if (!postgres.isRunning()) postgres.start();

        if (serverStarted.compareAndSet(false, true)) {

            System.setProperty("DB_NAME", postgres.getDatabaseName());
            System.setProperty("DB_USER", postgres.getUsername());
            System.setProperty("DB_PASSWORD", postgres.getPassword());
            System.setProperty("DB_PORT", postgres.getMappedPort(5432).toString());
            System.setProperty("APP_ENV", "test");
            System.setProperty("AWS_SECRET_NAME", "test");
            System.setProperty("AWS_SECRET_ID", "sad09w3k49rf04jfo3f80r2-30le43");

            AppBootstrapper.boot();

            Runtime.getRuntime().addShutdownHook(new Thread(() -> {
                postgres.stop();

                System.clearProperty("DB_NAME");
                System.clearProperty("DB_USER");
                System.clearProperty("DB_PASSWORD");
                System.clearProperty("DB_PORT");
                System.clearProperty("AWS_SECRET_NAME");
                System.clearProperty("AWS_SECRET_ID");
            }));
        }

        RestAssured.requestSpecification = null;
        RestAssured.baseURI = "http://localhost";
        RestAssured.port = 3000;
    }

    @AfterAll
    static void cleanDatabaseState() {
        LOG.info("Cleaning database...");
        String truncateSql = "TRUNCATE TABLE loan, book, customer, admin_user, identity RESTART IDENTITY CASCADE";

        String jdbcUrl = postgres.getJdbcUrl();
        String dbUser = postgres.getUsername();
        String dbPassword = postgres.getPassword();

        try (var conn = DriverManager.getConnection(jdbcUrl, dbUser, dbPassword);
                var stmt = conn.createStatement()) {

            stmt.executeUpdate(truncateSql);

            LOG.info("Database truncated successfully");

        } catch (SQLException e) {
            LOG.error("Failed to execute truncate on the database: " + e.getMessage(), e);
        }
    }

    protected static void authenticateTestAdmin() {
        String setupPayload = """
                    {
                        "name": "E2E Super Administrator",
                        "email": "e2e.admin@test.com",
                        "password": "N0tCommon-LongPassword!2026"
                    }
                    """;

        RestAssured.given()
                .contentType(ContentType.JSON)
                .header("X-Setup-Token", SETUP_TOKEN)
                .body(setupPayload)
                .when()
                .post("/setup/super-admin")
                .then()
                .statusCode(201);

        String superAdminLoginPayload = """
                    {
                        "email": "e2e.admin@test.com",
                        "password": "N0tCommon-LongPassword!2026"
                    }
                    """;

        String superAdminAccessToken = RestAssured.given()
                .contentType(ContentType.JSON)
                .body(superAdminLoginPayload)
                .when()
                .post("/auth/login")
                .then()
                .statusCode(200)
                .extract()
                .path("accessToken");

        String createAdminPayload = """
                {
                    "name": "E2E Administrator",
                    "email": "e2e.business-admin@test.com",
                    "role": "ADMIN"
                }
                """;

        String activationToken = RestAssured.given()
                .contentType(ContentType.JSON)
                .header("Authorization", "Bearer " + superAdminAccessToken)
                .body(createAdminPayload)
                .when()
                .post("/users")
                .then()
                .statusCode(201)
                .extract()
                .path("activationToken");

        String activateAdminPayload = """
                {
                    "token": "%s",
                    "password": "N0tCommon-LongPassword!2026"
                }
                """.formatted(activationToken);

        RestAssured.given()
                .contentType(ContentType.JSON)
                .body(activateAdminPayload)
                .when()
                .post("/auth/activate")
                .then()
                .statusCode(204);

        String adminLoginPayload = """
                {
                    "email": "e2e.business-admin@test.com",
                    "password": "N0tCommon-LongPassword!2026"
                }
                """;

        accessToken = RestAssured.given()
                .contentType(ContentType.JSON)
                .body(adminLoginPayload)
                .when()
                .post("/auth/login")
                .then()
                .statusCode(200)
                .extract()
                .path("accessToken");

        RestAssured.requestSpecification = new RequestSpecBuilder()
                .addHeader("Authorization", "Bearer " + accessToken)
                .build();
    }

    protected static RequestSpecification authenticated() {
        return RestAssured.given().header("Authorization", "Bearer " + accessToken);
    }
}
