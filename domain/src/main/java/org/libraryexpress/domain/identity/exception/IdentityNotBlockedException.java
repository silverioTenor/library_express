package org.libraryexpress.domain.identity.exception;

import static org.libraryexpress.domain.core.exception.DomainErrorType.BUSINESS_VIOLATION;

import org.libraryexpress.domain.core.exception.DomainException;

public final class IdentityNotBlockedException extends DomainException {

    public IdentityNotBlockedException() {
        super(BUSINESS_VIOLATION, "The account is not blocked.");
    }
}
