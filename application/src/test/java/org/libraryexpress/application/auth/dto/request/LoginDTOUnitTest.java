package org.libraryexpress.application.auth.dto.request;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.libraryexpress.application.UnitTest;
import org.libraryexpress.domain.core.exception.InvalidArgumentException;

@UnitTest
@DisplayName("LoginDTO - Unit Test")
class LoginDTOUnitTest {

    @Test
    @DisplayName("Should create the request when e-mail and password are present")
    void shouldCreateRequest_whenFieldsAreValid() {
        LoginDTO request = new LoginDTO("operator@example.com", "any-password");

        assertEquals("operator@example.com", request.email());
        assertEquals("any-password", request.password());
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   "})
    @DisplayName("Should reject a missing e-mail")
    void shouldReject_whenEmailIsMissing(String email) {
        assertThrows(InvalidArgumentException.class, () -> new LoginDTO(email, "any-password"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"not-an-email", "a@", "@example.com", "a b@example.com"})
    @DisplayName("Should reject an e-mail in an invalid format")
    void shouldReject_whenEmailFormatIsInvalid(String email) {
        assertThrows(InvalidArgumentException.class, () -> new LoginDTO(email, "any-password"));
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   "})
    @DisplayName("Should reject a missing password")
    void shouldReject_whenPasswordIsMissing(String password) {
        assertThrows(InvalidArgumentException.class, () -> new LoginDTO("operator@example.com", password));
    }

    @Test
    @DisplayName("Should never expose the password in toString")
    void shouldMaskPassword_whenPrinted() {
        String text = new LoginDTO("operator@example.com", "secret-value").toString();

        assertFalse(text.contains("secret-value"));
    }
}
