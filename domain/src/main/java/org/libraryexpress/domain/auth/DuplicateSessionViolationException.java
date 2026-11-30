package org.libraryexpress.domain.auth;

import static org.libraryexpress.domain.core.exception.DomainErrorType.BUSINESS_VIOLATION;

import org.libraryexpress.domain.core.exception.DomainException;

public class DuplicateSessionViolationException extends DomainException {

    public DuplicateSessionViolationException() {
        super(BUSINESS_VIOLATION, "An active session already exists for this user");
    }

    public DuplicateSessionViolationException(String message) {
        super(BUSINESS_VIOLATION, message);
    }
}
