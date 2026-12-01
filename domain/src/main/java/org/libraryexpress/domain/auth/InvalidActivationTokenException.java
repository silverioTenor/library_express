package org.libraryexpress.domain.auth;

import static org.libraryexpress.domain.core.exception.DomainErrorType.INVALID_DATA;

import org.libraryexpress.domain.core.exception.DomainException;

public final class InvalidActivationTokenException extends DomainException {

    public InvalidActivationTokenException() {
        super(INVALID_DATA, "Activation token is invalid or has expired.");
    }
}
