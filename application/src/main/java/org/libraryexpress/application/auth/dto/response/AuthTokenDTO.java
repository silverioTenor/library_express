package org.libraryexpress.application.auth.dto.response;

public record AuthTokenDTO(String accessToken, String refreshToken, String tokenType, long expiresIn) {

    private static final String BEARER = "Bearer";

    public static AuthTokenDTO bearer(String accessToken, String refreshToken, long expiresIn) {
        return new AuthTokenDTO(accessToken, refreshToken, BEARER, expiresIn);
    }

    @Override
    public String toString() {
        return "AuthTokensDTO[accessToken=***, refreshToken=***, tokenType=%s, expiresIn=%d]"
                .formatted(tokenType, expiresIn);
    }
}
