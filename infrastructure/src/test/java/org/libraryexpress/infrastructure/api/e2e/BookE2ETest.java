package org.libraryexpress.infrastructure.api.e2e;

import static io.restassured.RestAssured.*;
import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import io.restassured.http.ContentType;
import java.util.List;
import org.junit.jupiter.api.*;
import org.libraryexpress.application.book.dto.response.BookDTO;
import org.libraryexpress.infrastructure.E2ETest;

@E2ETest
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
@DisplayName("Book Aggregate Endpoints - E2E Test")
class BookE2ETest extends E2EBaseConfig {

    @BeforeAll
    static void authenticateRequests() {
        authenticateTestAdmin();
    }

    @Test
    @Order(1)
    @DisplayName("Should register successfully a book and receive a 201 status code")
    void shouldRegisterBook_whenExecutingFullHappyPath() {
        String bookPayload = """
            {
                "isbn": "9788520923580",
                "title": "Clean Architecture Modern Java",
                "author": "John Doe",
                "publicationYear": 2026,
                "status": "AVAILABLE"
            }
            """;

        authenticated()
                .contentType(ContentType.JSON)
                .header("X-Trace-Id", "7278e119-b087-4528-87bd-a5e8809b9c49")
                .body(bookPayload)
                .when()
                .post("/books")
                .then()
                .statusCode(201);
    }

    @Test
    @Order(2)
    @DisplayName("Should get a book by isbn when the data provided is valid")
    void shouldGetBookPreviouslySaved_whenProvideValidIsbn() {
        authenticated()
                .contentType(ContentType.JSON)
                .when()
                .get("/books/9788520923580")
                .then()
                .statusCode(200)
                .body("title", equalTo("Clean Architecture Modern Java"))
                .body("authors", equalTo(List.of("John Doe")))
                .body("publicationYear", equalTo(2026))
                .body("status", equalTo("AVAILABLE"));
    }

    @Test
    @Order(3)
    @DisplayName("Should get a book by isbn when the data provided is valid")
    void shouldSuccessfullyListBooks_whenCallEndpoint() {
        BookDTO bookDto = authenticated().get("/books/9788520923580").as(BookDTO.class);

        authenticated()
                .contentType(ContentType.JSON)
                .param("id", bookDto.id())
                .when()
                .get("/books")
                .then()
                .statusCode(200)
                .body("items", hasSize(1))
                .body("items[0].id", is(bookDto.id()));

        authenticated()
                .contentType(ContentType.JSON)
                .param("isbn", bookDto.isbn())
                .when()
                .get("/books")
                .then()
                .statusCode(200)
                .body("items", hasSize(1))
                .body("items[0].id", is(bookDto.id()));

        authenticated()
                .contentType(ContentType.JSON)
                .when()
                .get("/books")
                .then()
                .statusCode(200)
                .body("items", hasSize(1))
                .body("page", is(0))
                .body("limit", is(1))
                .body("totalPages", is(1))
                .body("total", is(1))
                .body("items[0].id", is(bookDto.id()));

        authenticated()
                .contentType(ContentType.JSON)
                .param("page", 1)
                .param("limit", 5)
                .when()
                .get("/books")
                .then()
                .statusCode(200)
                .body("page", is(1))
                .body("limit", is(5))
                .body("totalPages", is(0))
                .body("total", is(1));
    }

    @Test
    @Order(4)
    @DisplayName(
            "Should throw an error with status code 409 when trying register a new book with isbn previous registered")
    void shouldThrowConflictError_whenTryingRegisterNewBookWithISBNPreviousRegistered() {
        String bookPayload = """
            {
                "isbn": "9788520923580",
                "title": "New Book",
                "author": "Another Author",
                "publicationYear": 1999,
                "status": "AVAILABLE"
            }
            """;

        authenticated()
                .contentType(ContentType.JSON)
                .body(bookPayload)
                .when()
                .post("/books")
                .then()
                .statusCode(409)
                .body(
                        "message",
                        equalTo("It is not permitted to register a book with an isbn that is already in use."));
    }

    @Test
    @Order(5)
    @DisplayName("Should throw an error with status code 400 when provide an invalid isbn")
    void shouldThrowError_whenProvideAnInvalidIsbn() {
        authenticated()
                .contentType(ContentType.JSON)
                .when()
                .get("/books/995-29-6XL01-22-4")
                .then()
                .statusCode(400)
                .body("message", containsString("Invalid isbn format provided:"));
    }

    @Test
    @Order(6)
    @DisplayName("Should register a book from the fake metadata gateway without calling the external service")
    void shouldRegisterBookFromFakeGateway_whenIsbnIsOmittedInTestEnvironment() {
        String bookPayload = """
            {
                "title": "E2E Fake Gateway Book",
                "author": "Test Author",
                "publicationYear": 2020,
                "status": "AVAILABLE"
            }
            """;

        String bookId = authenticated()
                .contentType(ContentType.JSON)
                .body(bookPayload)
                .when()
                .post("/books")
                .then()
                .statusCode(201)
                .extract()
                .path("id");
        assertNotNull(bookId);
    }
}
