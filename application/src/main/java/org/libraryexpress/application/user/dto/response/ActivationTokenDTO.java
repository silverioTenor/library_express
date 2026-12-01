package org.libraryexpress.application.user.dto.response;

import java.time.Instant;
import java.util.UUID;

public record ActivationTokenDTO(UUID id, String activationToken, Instant expiresAt) {

    @Override
    public String toString() {
        return "ActivationTokenDTO[id=%s, activationToken=***, expiresAt=%s]".formatted(id, expiresAt);
    }
}
