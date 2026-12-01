package org.libraryexpress.application.auth;

public record RequestMetadata(String traceId, String clientIp) {

    public RequestMetadata {
        traceId = sanitize(traceId);
        clientIp = sanitize(clientIp);
    }

    private static String sanitize(String value) {
        if (value == null || value.isBlank()) {
            return "unknown";
        }
        return value.replace("\r", "").replace("\n", "");
    }
}
