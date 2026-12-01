package org.libraryexpress.infrastructure.api.routing;

import java.util.UUID;
import org.libraryexpress.application.auth.RequestMetadata;
import org.libraryexpress.application.auth.RequestMetadataContext;
import org.libraryexpress.infrastructure.config.logging.LogTrace;

public class LogTraceFilter implements HttpFilter {
    private static final String TRACE_HEADER = "X-Trace-Id";

    @Override
    public void doFilter(HttpContextRequest request, HttpContextResponse response, CustomHttpHandler next)
            throws Exception {
        String inboundId = request.getHeader(TRACE_HEADER);

        String resolvedId = (inboundId != null && !inboundId.isBlank())
                ? inboundId
                : UUID.randomUUID().toString();

        try {
            LogTrace.start(resolvedId);
            RequestMetadataContext.set(new RequestMetadata(resolvedId, request.getHeader("X-Real-IP")));
            response.setHeader(TRACE_HEADER, resolvedId);
            next.handle(request, response);
        } finally {
            RequestMetadataContext.clear();
            LogTrace.clear();
        }
    }
}
