package org.libraryexpress.application.user.dto.request;

import org.libraryexpress.domain.core.exception.InvalidArgumentException;
import org.libraryexpress.domain.user.enums.Role;

public record CreateUserDTO(String name, String email, Role role) {

    public CreateUserDTO {
        if (name == null || name.isBlank()) {
            throw new InvalidArgumentException("Name is required.");
        }
        if (email == null || email.isBlank()) {
            throw new InvalidArgumentException("Email is required.");
        }
        if (role == null) {
            throw new InvalidArgumentException("Role is required.");
        }
    }
}
