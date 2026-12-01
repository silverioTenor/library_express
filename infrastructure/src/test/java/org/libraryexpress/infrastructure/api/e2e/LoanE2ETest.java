package org.libraryexpress.infrastructure.api.e2e;

import static io.restassured.RestAssured.*;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.is;
import static org.junit.jupiter.api.Assertions.*;

import io.restassured.common.mapper.TypeRef;
import io.restassured.http.ContentType;
import java.sql.DriverManager;
import java.util.UUID;
import org.junit.jupiter.api.*;
import org.libraryexpress.application.book.dto.response.BookDTO;
import org.libraryexpress.application.customer.dto.response.CustomerDTO;
import org.libraryexpress.application.loan.dto.response.CreateLoanResponseDTO;
import org.libraryexpress.application.loan.dto.response.LoanDTO;
import org.libraryexpress.domain.core.dto.OutputPaginationDto;
import org.libraryexpress.infrastructure.E2ETest;

@E2ETest
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
@DisplayName("Loan Aggregate endpoint - E2E Test")
public class LoanE2ETest extends E2EBaseConfig {

    @BeforeAll
    static void authenticateRequests() {
        authenticateTestAdmin();
    }

    @Test
    @Order(1)
    @DisplayName("Should create a new loan when all data provided is valid")
    void shouldCreateLoanSuccessfully_whenProvideValidData() {
        TestDataFactory.createCustomer("j.doe@test.com");
        TestDataFactory.createBook("9788535902778");

        var customer = TestDataFactory.getCustomer("j.doe@test.com");
        var book = TestDataFactory.getBook("9788535902778");

        String payload = """
                {
                    "customerId": "%s",
                    "bookId": "%s"
                }
                """.formatted(customer.id(), book.id());

        authenticated()
                .contentType(ContentType.JSON)
                .body(payload)
                .when()
                .post("/loans")
                .then()
                .statusCode(201);
    }

    @Test
    @Order(2)
    @DisplayName("Should search loans when provide a valid parameters")
    void shouldSearchLoansSuccessfully_whenProvideValidParameters() {
        var customer = TestDataFactory.getCustomer("j.doe@test.com");
        var book = TestDataFactory.getBook("9788535902778");

        authenticated()
                .contentType(ContentType.JSON)
                .param("customerId", customer.id())
                .when()
                .get("/loans")
                .then()
                .statusCode(200);

        authenticated()
                .contentType(ContentType.JSON)
                .param("bookId", book.id())
                .when()
                .get("/loans")
                .then()
                .statusCode(200)
                .body("items[0].bookId", is(book.id()));

        authenticated()
                .contentType(ContentType.JSON)
                .param("statuses", "ACTIVE")
                .when()
                .get("/loans")
                .then()
                .statusCode(200);
    }

    @Test
    @Order(3)
    @DisplayName("Should list all loans when no provide parameters")
    void shouldListAllLoansSuccessfully_whenNoProvideParameters() {
        TestDataFactory.createBook("9780306406157");

        var customer = TestDataFactory.getCustomer("j.doe@test.com");
        var book = TestDataFactory.getBook("9780306406157");

        String payload = """
                {
                    "customerId": "%s",
                    "bookId": "%s"
                }
                """.formatted(customer.id(), book.id());

        // Create new loan
        given().contentType(ContentType.JSON)
                .body(payload)
                .when()
                .post("/loans")
                .then()
                .statusCode(201);

        // List all loans
        given().contentType(ContentType.JSON)
                .queryParam("page", 1)
                .queryParam("limit", 1)
                .when()
                .get("/loans")
                .then()
                .statusCode(200)
                .body("items.size()", is(1))
                .body("page", is(1))
                .body("limit", is(1))
                .body("totalPages", is(2))
                .body("total", is(2));
    }

    @Test
    @Order(4)
    @DisplayName("Should close a loan when the status is active")
    void shouldCloseLoan_whenStatusIsActive() {
        TestDataFactory.createCustomer("nix.t@test.com");
        TestDataFactory.createBook("979-8-4092-9140-2");

        var customer = TestDataFactory.getCustomer("nix.t@test.com");
        var book = TestDataFactory.getBook("979-8-4092-9140-2");

        assertNotNull(customer);
        assertNotNull(book);

        String payload = """
                {
                    "customerId": "%s",
                    "bookId": "%s"
                }
                """.formatted(customer.id(), book.id());

        var loanId = given().contentType(ContentType.JSON)
                .body(payload)
                .when()
                .post("/loans")
                .as(CreateLoanResponseDTO.class);

        assertNotNull(loanId);

        given().contentType(ContentType.JSON)
                .header("X-Trace-Id", "08004816-4be3-4d5f-96b8-119c78db1e52")
                .pathParam("loanId", loanId.id())
                .when()
                .post("/loans/{loanId}/returns")
                .then()
                .statusCode(200)
                .body("status", is("success"))
                .body("message", is("Book returned."));
    }

    @Test
    @Order(4)
    @DisplayName("Should set loan status to overdue when the book is returned past the due date")
    void shouldSetLoanStatusToOverdue_whenBookIsReturnedPastTheDueDate() {
        TestDataFactory.createCustomer("emmy.t@test.com");
        TestDataFactory.createBook("978-2-3885-1775-2");

        var customer = TestDataFactory.getCustomer("emmy.t@test.com");
        var book = TestDataFactory.getBook("978-2-3885-1775-2");

        String loanId = UUID.randomUUID().toString();
        TestDataFactory.createLoan(loanId, customer.id(), book.id(), "ACTIVE");

        assertNotNull(customer);
        assertNotNull(book);

        given().contentType(ContentType.JSON)
                .header("X-Trace-Id", "08004816-4be3-4d5f-96b8-119c78db1e52")
                .pathParam("loanId", loanId)
                .when()
                .post("/loans/{loanId}/returns")
                .then()
                .statusCode(200)
                .body("status", is("warning"))
                .body("message", is("Book returned, but a late fee is pending."));
    }

    @Test
    @Order(4)
    @DisplayName("Should close a loan when the status is overdue")
    void shouldCloseLoan_whenStatusIsOverdue() {
        var customer = TestDataFactory.getCustomer("j.doe@test.com");
        var book = TestDataFactory.getBook("9788535902778");

        String loanId = UUID.randomUUID().toString();
        TestDataFactory.createLoan(loanId, customer.id(), book.id(), "OVERDUE");

        given().contentType(ContentType.JSON)
                .header("X-Trace-Id", "08004816-4be3-4d5f-96b8-119c78db1e52")
                .pathParam("loanId", loanId)
                .when()
                .patch("/loans/{loanId}/close-overdue")
                .then()
                .statusCode(204);
    }

    @Test
    @Order(5)
    @DisplayName("Should throw an error when trying to create a loan without customer or book")
    void shouldThrowError_whenTryingCreateLoanWithoutCustomerOrBook() {
        TestDataFactory.createCustomer("hellen.doe@test.com");
        TestDataFactory.createBook("9788520921579");

        var customer = TestDataFactory.getCustomer("hellen.doe@test.com");
        var book = TestDataFactory.getBook("9788520921579");

        String firstPayload = """
                {
                    "customerId": "%s",
                    "bookId": "9780140283334"
                }
                """.formatted(customer.id());

        given().contentType(ContentType.JSON)
                .body(firstPayload)
                .when()
                .post("/loans")
                .then()
                .statusCode(404)
                .body("message", equalTo("Book not Found!"));

        String secondPayload = """
                {
                    "customerId": "invalid-customer-id",
                    "bookId": "%s"
                }
                """.formatted(book.id());

        given().contentType(ContentType.JSON)
                .body(secondPayload)
                .when()
                .post("/loans")
                .then()
                .statusCode(404)
                .body("message", equalTo("Customer not found!"));
    }

    @Test
    @Order(6)
    @DisplayName("Should throw an error when trying to create a loan with a book unavailable")
    void shouldThrowError_whenTryingCreateLoanWithBookUnavailable() {
        var book = TestDataFactory.getBook("9788535902778");
        var customer = TestDataFactory.getCustomer("hellen.doe@test.com");

        String firstPayload = """
                {
                    "customerId": "%s",
                    "bookId": "%s"
                }
                """.formatted(customer.id(), book.id());

        given().contentType(ContentType.JSON)
                .body(firstPayload)
                .when()
                .post("/loans")
                .then()
                .statusCode(422)
                .body("message", equalTo("Book is not available."));
    }

    @Test
    @Order(7)
    @DisplayName("Should throw an error when trying to create a loan for a customer who has another overdue loan")
    void shouldThrowError_whenTryingCreateLoanForCustomerWhichHasAnotherOverdue() {
        TestDataFactory.createBook("9780307277671");

        var book = TestDataFactory.getBook("9780307277671");
        var customer = TestDataFactory.getCustomer("hellen.doe@test.com");

        String loanId = UUID.randomUUID().toString();
        TestDataFactory.createLoan(loanId, customer.id(), book.id(), "OVERDUE");

        String payload = """
                {
                    "customerId": "%s",
                    "bookId": "%s"
                }
                """.formatted(customer.id(), book.id());

        given().contentType(ContentType.JSON)
                .body(payload)
                .when()
                .post("/loans")
                .then()
                .statusCode(422)
                .body("message", equalTo("Customer has a pending overdue return."));
    }

    @Test
    @Order(8)
    @DisplayName(
            "Should throw an error when trying to create a loan for a customer has reached the maximum limit of active loans")
    void shouldThrowError_whenTryingCreateLoanForCustomerHasReachedTheMaximumLimitOfActiveLoans() {
        TestDataFactory.createBook("9788571641693");

        var book = TestDataFactory.getBook("9788571641693");
        var customer = TestDataFactory.getCustomer("j.doe@test.com");

        String payload = """
                {
                    "customerId": "%s",
                    "bookId": "%s"
                }
                """.formatted(customer.id(), book.id());

        given().contentType(ContentType.JSON)
                .body(payload)
                .when()
                .post("/loans")
                .then()
                .statusCode(422)
                .body("message", equalTo("Customer has reached the maximum limit of active loans."));
    }

    @Test
    @Order(9)
    @DisplayName("Should throw an error when trying to search with invalid parameters")
    void shouldThrowError_whenTryingSearchWithInvalidParameters() {
        given().contentType(ContentType.JSON)
                .queryParam("statuses", "PENDING")
                .when()
                .get("/loans")
                .then()
                .statusCode(400)
                .body("message", equalTo("Invalid status values provided in query params."));

        given().contentType(ContentType.JSON)
                .queryParam("statuses", "invalid")
                .when()
                .get("/loans")
                .then()
                .statusCode(400)
                .body("message", equalTo("Invalid status values provided in query params."));
    }

    @Test
    @Order(10)
    @DisplayName("Should throw an error when trying return loan with an invalid ID")
    void shouldThrowError_whenTryingReturnLoanWithInvalidId() {
        given().contentType(ContentType.JSON)
                .pathParam("loanId", "invalid-loan-id")
                .when()
                .post("/loans/{loanId}/returns")
                .then()
                .statusCode(404)
                .body("message", equalTo("No loan found matching the provided parameters."));
    }

    @Test
    @Order(11)
    @DisplayName("Should throw an error when trying close an overdue loan witch status is another")
    void shouldThrowError_whenTryingCloseOverdueLoan() {
        given().contentType(ContentType.JSON)
                .pathParam("loanId", "invalid-loan-id")
                .when()
                .patch("/loans/{loanId}/close-overdue")
                .then()
                .statusCode(404)
                .body("message", equalTo("Loan not found!"));

        var customer = TestDataFactory.getCustomer("j.doe@test.com");
        var loans = TestDataFactory.getPagedLoans("", customer.id(), "ACTIVE");
        var loan = loans.items().stream().findFirst();

        if (loan.isEmpty()) throw new RuntimeException("TEST FAILED: No loan found!");

        given().contentType(ContentType.JSON)
                .pathParam("loanId", loan.get().id())
                .when()
                .patch("/loans/{loanId}/close-overdue")
                .then()
                .statusCode(422)
                .body("message", equalTo("Only overdue loans can be closed through this flow."));
    }

    private static class TestDataFactory {

        static void createCustomer(String email) {
            String payload = """
                    {
                        "name": "John Doe",
                        "email": "%s"
                    }
                    """.formatted(email);

            given().contentType(ContentType.JSON)
                    .header("X-Trace-Id", "e84830f5-a167-4748-9a31-7c3fb0f99165")
                    .body(payload)
                    .when()
                    .post("/customers")
                    .then()
                    .statusCode(201);
        }

        static CustomerDTO getCustomer(String email) {
            var result = get("/customers?email=" + email).as(new TypeRef<OutputPaginationDto<CustomerDTO>>() {});

            assertNotNull(result.items());

            return result.items().getFirst();
        }

        static void createBook(String isbn) {
            String payload = """
                    {
                        "isbn": "%s",
                        "title": "Clean Architecture Modern Java",
                        "author": "John Doe",
                        "publicationYear": 2026,
                        "status": "AVAILABLE"
                    }
                    """.formatted(isbn);

            given().contentType(ContentType.JSON)
                    .header("X-Trace-Id", "7278e119-b087-4528-87bd-a5e8809b9c49")
                    .body(payload)
                    .when()
                    .post("/books")
                    .then()
                    .statusCode(201);
        }

        static BookDTO getBook(String isbn) {
            return get("books/{isbn}", isbn).as(BookDTO.class);
        }

        static OutputPaginationDto<LoanDTO> getPagedLoans(String... parameterValues) {
            String[] parameterNames = {"bookId", "customerId", "statuses"};

            var request = given().contentType(ContentType.JSON);

            int limit = Math.min(parameterValues.length, parameterNames.length);

            for (var i = 0; i < limit; i++) {
                request.param(parameterNames[i], parameterValues[i]);
            }

            return request.when()
                    .get("/loans")
                    .then()
                    .statusCode(200)
                    .extract()
                    .body()
                    .as(new TypeRef<OutputPaginationDto<LoanDTO>>() {});
        }

        static void createLoan(String loanId, String customerId, String bookId, String status) {
            String sql = """
                INSERT INTO loan (id, book_id, customer_id, status, start_date, end_date)
                VALUES (?, ?, ?, ?, NOW() - INTERVAL '20 days', NOW() - INTERVAL '5 days')
            """;

            String jdbcUrl = postgres.getJdbcUrl();
            String dbUser = postgres.getUsername();
            String dbPassword = postgres.getPassword();

            try (var conn = DriverManager.getConnection(jdbcUrl, dbUser, dbPassword);
                    var stmt = conn.prepareStatement(sql)) {

                stmt.setObject(1, UUID.fromString(loanId));
                stmt.setObject(2, UUID.fromString(bookId));
                stmt.setObject(3, UUID.fromString(customerId));
                stmt.setString(4, status);
                stmt.executeUpdate();

            } catch (java.sql.SQLException e) {
                throw new RuntimeException(
                        "Test execution collapse seeding overdue loan simulation record into container baseline", e);
            }
        }
    }
}
