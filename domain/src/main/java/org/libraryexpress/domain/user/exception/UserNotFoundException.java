package org.libraryexpress.domain.user.exception;

import static org.libraryexpress.domain.core.exception.DomainErrorType.RESOURCE_NOT_FOUND;

import org.libraryexpress.domain.core.exception.DomainException;

public final class UserNotFoundException extends DomainException {

    public UserNotFoundException() {
        super(RESOURCE_NOT_FOUND, "User not found.");
    }
}
