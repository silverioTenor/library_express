package org.libraryexpress.domain.auth.entity;

import static org.libraryexpress.domain.auth.enums.SessionType.ACTIVATION;
import static org.libraryexpress.domain.auth.enums.SessionType.AUTH;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.libraryexpress.domain.auth.enums.SessionType;
import org.libraryexpress.domain.core.exception.InvalidArgumentException;

public final class Session {

    private static final Duration AUTH_LIFETIME = Duration.ofHours(12);
    private static final Duration ACTIVATION_LIFETIME = Duration.ofHours(12);

    private final UUID id;
    private final UUID identityId;
    private final SessionType type;
    private final Instant createdAt;
    private final Instant expiresAt;
    private final Instant revokedAt;

    private Session(
            UUID id, UUID identityId, SessionType type, Instant createdAt, Instant expiresAt, Instant revokedAt) {
        this.id = id;
        this.identityId = identityId;
        this.type = type;
        this.createdAt = createdAt;
        this.expiresAt = expiresAt;
        this.revokedAt = revokedAt;

        this.validate();
    }

    public static Session create(UUID identityId, Clock clock) {
        return create(identityId, AUTH, AUTH_LIFETIME, clock);
    }

    public static Session createActivation(UUID identityId, Clock clock) {
        return createActivation(identityId, clock, ACTIVATION_LIFETIME);
    }

    public static Session createActivation(UUID identityId, Clock clock, Duration lifetime) {
        if (lifetime == null || lifetime.isZero() || lifetime.isNegative()) {
            throw new InvalidArgumentException("Activation session lifetime must be positive.");
        }
        return create(identityId, ACTIVATION, lifetime, clock);
    }

    private static Session create(UUID identityId, SessionType type, Duration lifetime, Clock clock) {
        Instant createdAt = Instant.now(clock);
        Instant expiresAt = createdAt.plus(lifetime);
        return new Session(UUID.randomUUID(), identityId, type, createdAt, expiresAt, null);
    }

    public static Session restore(
            UUID id, UUID identityId, SessionType type, Instant createdAt, Instant expiresAt, Instant revokedAt) {
        return new Session(id, identityId, type, createdAt, expiresAt, revokedAt);
    }

    private void validate() {
        List<String> errors = new ArrayList<>();

        if (id == null) errors.add("id cannot be null");
        if (identityId == null) errors.add("identityId cannot be null");
        if (type == null) errors.add("type cannot be null");
        if (createdAt == null) errors.add("createdAt cannot be null");
        if (expiresAt == null) errors.add("expiresAt cannot be null");
        if (createdAt != null && expiresAt != null && !expiresAt.isAfter(createdAt)) {
            errors.add("expiresAt must be after createdAt");
        }

        if (!errors.isEmpty()) {
            throw new InvalidArgumentException(errors.toString());
        }
    }

    public boolean isActive(Clock clock) {
        return revokedAt == null && Instant.now(clock).isBefore(expiresAt);
    }

    public UUID getId() {
        return id;
    }

    public UUID getIdentityId() {
        return identityId;
    }

    public SessionType getType() {
        return type;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }

    public Instant getRevokedAt() {
        return revokedAt;
    }

    @Override
    public boolean equals(Object other) {
        if (!(other instanceof Session session)) {
            return false;
        }

        return Objects.equals(id, session.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }
}
