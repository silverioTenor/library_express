package org.libraryexpress.domain.auth;

import static org.libraryexpress.domain.core.exception.DomainErrorType.BUSINESS_VIOLATION;

import org.libraryexpress.domain.core.exception.DomainException;

public final class BlockedIdentityException extends DomainException {

    public BlockedIdentityException() {
        super(BUSINESS_VIOLATION, "The account is blocked and must be unlocked before issuing an activation token.");
    }
}
