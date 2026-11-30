package org.libraryexpress.application.auth.dto.request;

import java.util.ArrayList;
import java.util.List;
import org.libraryexpress.domain.core.exception.InvalidArgumentException;
import org.libraryexpress.domain.core.valueobject.Email;

public record LoginDTO(String email, String password) {

    public LoginDTO {
        List<String> errors = new ArrayList<>();

        if (email == null || email.isBlank()) {
            errors.add("Email is required.");
        } else {
            try {
                Email.of(email);
            } catch (InvalidArgumentException e) {
                errors.add(e.getMessage());
            }
        }

        if (password == null || password.isBlank()) errors.add("Password is required.");

        if (!errors.isEmpty()) {
            throw new InvalidArgumentException(errors.toString());
        }
    }

    @Override
    public String toString() {
        return "LoginDTO[email=%s, password=***]".formatted(email);
    }
}
