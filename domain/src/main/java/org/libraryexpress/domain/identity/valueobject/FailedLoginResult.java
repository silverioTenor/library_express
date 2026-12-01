package org.libraryexpress.domain.identity.valueobject;

import java.time.Instant;
import org.libraryexpress.domain.identity.enums.IdentityStatus;

public record FailedLoginResult(IdentityStatus status, int failedAttempts, Instant lockedUntil) {}
