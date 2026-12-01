package org.libraryexpress.application.user.usecase;

import java.util.UUID;
import org.libraryexpress.application.auth.AuthContext;
import org.libraryexpress.application.auth.RequestMetadata;
import org.libraryexpress.application.auth.RequestMetadataContext;
import org.libraryexpress.domain.core.exception.PermissionDeniedException;
import org.libraryexpress.domain.core.logging.CustomLogger;
import org.libraryexpress.domain.core.logging.CustomLoggerFactory;
import org.libraryexpress.domain.identity.enums.IdentityStatus;
import org.libraryexpress.domain.identity.exception.IdentityNotBlockedException;
import org.libraryexpress.domain.user.entity.User;
import org.libraryexpress.domain.user.exception.UserNotFoundException;
import org.libraryexpress.domain.user.repository.UserRepository;

public final class UnlockUser {

    private static final CustomLogger LOG = CustomLoggerFactory.getLogger(UnlockUser.class);

    private final UserRepository userRepository;

    public UnlockUser(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    public void execute(UUID userId) {
        var actor = AuthContext.user();
        User target = userRepository.getById(userId).orElseThrow(UserNotFoundException::new);

        if (!actor.role().canCreate(target.getRole())) {
            throw new PermissionDeniedException();
        }
        if (target.getIdentity().getStatus() != IdentityStatus.BLOCKED) {
            throw new IdentityNotBlockedException();
        }
        if (!userRepository.unlock(target.getIdentity().getId())) {
            throw new IdentityNotBlockedException();
        }

        logUnlock(actor.id(), target.getIdentity().getId());
    }

    private static void logUnlock(UUID actorId, UUID identityId) {
        RequestMetadata metadata = RequestMetadataContext.currentOrUnknown();
        LOG.info(
                "Identity {} unlocked by user {}. trace_id={} client_ip={}",
                identityId,
                actorId,
                metadata.traceId(),
                metadata.clientIp());
    }
}
