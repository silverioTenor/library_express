package org.libraryexpress.application.auth.dto.request;

import org.libraryexpress.domain.core.exception.InvalidArgumentException;

public record ActivateAccountDTO(String token, String password) {

    public ActivateAccountDTO {
        if (token == null || token.isBlank()) {
            throw new InvalidArgumentException("Activation token is required.");
        }
        if (password == null || password.isBlank()) {
            throw new InvalidArgumentException("Password is required.");
        }
    }

    @Override
    public String toString() {
        return "ActivateAccountDTO[token=***, password=***]";
    }
}
