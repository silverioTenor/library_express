package org.libraryexpress.infrastructure.security;

import static org.libraryexpress.infrastructure.exception.InfrastructureErrorType.SERVICE_UNAVAILABLE;

import java.time.Duration;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import org.libraryexpress.domain.core.logging.CustomLogger;
import org.libraryexpress.domain.core.logging.CustomLoggerFactory;
import org.libraryexpress.domain.identity.security.PasswordHasher;
import org.libraryexpress.domain.identity.valueobject.PasswordHash;
import org.libraryexpress.domain.identity.valueobject.PlainPassword;
import org.libraryexpress.infrastructure.exception.InfrastructureException;

/**
 * Bounds concurrent Argon2id computations, since each one allocates tens of MiB and the server runs one virtual thread
 * per request. A request that cannot get a slot within the queue timeout fails with 503 instead of piling up.
 */
public final class BoundedPasswordHasher implements PasswordHasher {

    private static final CustomLogger LOG = CustomLoggerFactory.getLogger(BoundedPasswordHasher.class);
    private static final String UNAVAILABLE_MESSAGE = "Service temporarily unavailable. Try again shortly.";

    private final PasswordHasher delegate;
    private final Semaphore slots;
    private final long queueTimeoutMs;

    public BoundedPasswordHasher(PasswordHasher delegate, int maxConcurrency, Duration queueTimeout) {
        if (maxConcurrency < 1) {
            throw new IllegalArgumentException("The hashing concurrency limit must be at least 1.");
        }
        if (queueTimeout == null || queueTimeout.isNegative()) {
            throw new IllegalArgumentException("The hashing queue timeout must not be negative.");
        }

        this.delegate = delegate;
        this.slots = new Semaphore(maxConcurrency, true);
        this.queueTimeoutMs = queueTimeout.toMillis();
    }

    @Override
    public PasswordHash hash(PlainPassword password) {
        acquire();
        try {
            return delegate.hash(password);
        } finally {
            slots.release();
        }
    }

    @Override
    public boolean verify(PlainPassword password, PasswordHash passwordHash) {
        acquire();
        try {
            return delegate.verify(password, passwordHash);
        } finally {
            slots.release();
        }
    }

    /** Only parses the stored PHC string, so it does not need a slot. */
    @Override
    public boolean needsRehash(PasswordHash passwordHash) {
        return delegate.needsRehash(passwordHash);
    }

    private void acquire() {
        try {
            if (!slots.tryAcquire(queueTimeoutMs, TimeUnit.MILLISECONDS)) {
                LOG.warn("Password hashing is saturated: no slot available within {} ms.", queueTimeoutMs);
                throw new InfrastructureException(SERVICE_UNAVAILABLE, UNAVAILABLE_MESSAGE);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new InfrastructureException(SERVICE_UNAVAILABLE, UNAVAILABLE_MESSAGE);
        }
    }
}
