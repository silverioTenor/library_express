package org.libraryexpress.domain.user.exception;

import static org.libraryexpress.domain.core.exception.DomainErrorType.DATA_CONFLICT;

import org.libraryexpress.domain.core.exception.DomainException;

public final class UniqueIdentityEmailViolationException extends DomainException {

    public UniqueIdentityEmailViolationException() {
        super(DATA_CONFLICT, "An account with this e-mail already exists.");
    }
}
