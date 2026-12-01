package org.libraryexpress.application.auth;

public final class RequestMetadataContext {

    private static final ThreadLocal<RequestMetadata> CURRENT = new ThreadLocal<>();

    private RequestMetadataContext() {}

    public static void set(RequestMetadata metadata) {
        CURRENT.set(metadata);
    }

    public static RequestMetadata currentOrUnknown() {
        RequestMetadata metadata = CURRENT.get();
        return metadata == null ? new RequestMetadata(null, null) : metadata;
    }

    public static void clear() {
        CURRENT.remove();
    }
}
