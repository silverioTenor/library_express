package org.libraryexpress.application.auth.dto.request;

import org.libraryexpress.domain.core.exception.InvalidArgumentException;

public record RefreshDTO(String refreshToken) {

    public RefreshDTO {
        if (refreshToken == null || refreshToken.isBlank()) {
            throw new InvalidArgumentException("Refresh token is required.");
        }
    }

    @Override
    public String toString() {
        return "RefreshDTO[refreshToken=***]";
    }
}
