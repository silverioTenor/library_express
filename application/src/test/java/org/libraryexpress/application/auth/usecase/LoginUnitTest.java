package org.libraryexpress.application.auth.usecase;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.libraryexpress.application.UnitTest;
import org.libraryexpress.application.auth.dto.request.LoginDTO;
import org.libraryexpress.application.auth.dto.response.AuthTokenDTO;
import org.libraryexpress.application.support.PassthroughTransactionManager;
import org.libraryexpress.domain.auth.entity.Session;
import org.libraryexpress.domain.auth.repository.SessionRepository;
import org.libraryexpress.domain.auth.security.IssuedToken;
import org.libraryexpress.domain.auth.security.TokenIssuer;
import org.libraryexpress.domain.core.exception.InvalidCredentialsException;
import org.libraryexpress.domain.core.repository.TransactionManager;
import org.libraryexpress.domain.identity.entity.Identity;
import org.libraryexpress.domain.identity.enums.IdentityStatus;
import org.libraryexpress.domain.identity.security.PasswordHasher;
import org.libraryexpress.domain.identity.valueobject.PasswordHash;
import org.libraryexpress.domain.user.entity.User;
import org.libraryexpress.domain.user.enums.Role;
import org.libraryexpress.domain.user.repository.UserRepository;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@UnitTest
@ExtendWith(MockitoExtension.class)
@DisplayName("Login - Unit Test")
class LoginUnitTest {

    private static final Instant NOW = Instant.parse("2026-11-28T12:00:00Z");
    private static final String EMAIL = "operator@example.com";
    private static final String PASSWORD = "N0tCommon-LongPassword!2026";
    private static final PasswordHash STORED_HASH = PasswordHash.of("$argon2id$v=19$m=65536,t=3,p=1$c2FsdA$aGFzaA");
    private static final PasswordHash DUMMY_HASH = PasswordHash.of("$argon2id$v=19$m=65536,t=3,p=1$ZHVtbXk$ZHVtbXk");

    @Mock
    private UserRepository userRepository;

    @Mock
    private SessionRepository sessionRepository;

    @Mock
    private PasswordHasher passwordHasher;

    @Mock
    private TokenIssuer tokenIssuer;

    private final TransactionManager transaction = spy(new PassthroughTransactionManager());

    private Login login() {
        return new Login(
                userRepository,
                sessionRepository,
                passwordHasher,
                DUMMY_HASH,
                tokenIssuer,
                transaction,
                Clock.fixed(NOW, ZoneOffset.UTC));
    }

    private static User userWith(Identity identity) {
        return User.create("Operator", Role.OPERATOR, identity, UUID.randomUUID());
    }

    private static User activeUser() {
        return userWith(Identity.createActive(EMAIL, STORED_HASH));
    }

    private void stubTokens() {
        when(tokenIssuer.issueAccess(any(), any(), any()))
                .thenReturn(new IssuedToken("access-token", NOW.plus(Duration.ofHours(1))));
        when(tokenIssuer.issueRefresh(any()))
                .thenReturn(new IssuedToken("refresh-token", NOW.plus(Duration.ofHours(1))));
    }

    private void stubFailureReset() {
        when(userRepository.resetLoginFailures(any())).thenReturn(true);
    }

    private void assertRefusedWithoutSession(LoginDTO request) {
        assertThrows(InvalidCredentialsException.class, () -> login().execute(request));

        verify(sessionRepository, never()).revoke(any(), any());
        verify(sessionRepository, never()).create(any());
        verifyNoInteractions(tokenIssuer);
    }

    @Test
    @DisplayName("Should end the previous session, open a new one and return both tokens")
    void shouldIssueTokens_whenCredentialsAreValid() {
        User user = activeUser();
        when(userRepository.getByEmail(EMAIL)).thenReturn(Optional.of(user));
        when(passwordHasher.verify(any(), any())).thenReturn(true);
        when(passwordHasher.needsRehash(STORED_HASH)).thenReturn(false);
        stubFailureReset();
        stubTokens();

        AuthTokenDTO response = login().execute(new LoginDTO(EMAIL, PASSWORD));

        assertEquals("access-token", response.accessToken());
        assertEquals("refresh-token", response.refreshToken());
        assertEquals("Bearer", response.tokenType());
        assertEquals(3600, response.expiresIn());

        UUID identityId = user.getIdentity().getId();
        ArgumentCaptor<Session> sessionCaptor = ArgumentCaptor.forClass(Session.class);
        InOrder order = inOrder(sessionRepository);
        order.verify(sessionRepository).create(sessionCaptor.capture());
        assertEquals(identityId, sessionCaptor.getValue().getIdentityId());
        verify(tokenIssuer).issueAccess(user.getId(), Role.OPERATOR, sessionCaptor.getValue());
        verify(tokenIssuer).issueRefresh(sessionCaptor.getValue());
    }

    @Test
    @DisplayName("Should refuse a wrong password with the generic error and no session")
    void shouldRefuse_whenPasswordIsWrong() {
        when(userRepository.getByEmail(EMAIL)).thenReturn(Optional.of(activeUser()));
        when(passwordHasher.verify(any(), eq(STORED_HASH))).thenReturn(false);

        assertRefusedWithoutSession(new LoginDTO(EMAIL, PASSWORD));
    }

    @Test
    @DisplayName("Should still verify a dummy hash when the e-mail is unknown")
    void shouldVerifyDummyHash_whenAccountIsUnknown() {
        when(userRepository.getByEmail(EMAIL)).thenReturn(Optional.empty());
        when(passwordHasher.verify(any(), eq(DUMMY_HASH))).thenReturn(false);

        assertRefusedWithoutSession(new LoginDTO(EMAIL, PASSWORD));

        verify(passwordHasher).verify(any(), eq(DUMMY_HASH));
    }

    @Test
    @DisplayName("Should still verify a dummy hash when the identity is pending activation")
    void shouldVerifyDummyHash_whenIdentityIsPending() {
        User pending = userWith(Identity.createPending(EMAIL));
        when(userRepository.getByEmail(EMAIL)).thenReturn(Optional.of(pending));
        when(passwordHasher.verify(any(), eq(DUMMY_HASH))).thenReturn(false);

        assertRefusedWithoutSession(new LoginDTO(EMAIL, PASSWORD));

        verify(passwordHasher).verify(any(), eq(DUMMY_HASH));
    }

    @Test
    @DisplayName("Should still verify a dummy hash when the identity is blocked")
    void shouldVerifyDummyHash_whenIdentityIsBlocked() {
        Identity blocked =
                Identity.restore(UUID.randomUUID(), EMAIL, STORED_HASH.value(), IdentityStatus.BLOCKED, 5, null);
        when(userRepository.getByEmail(EMAIL)).thenReturn(Optional.of(userWith(blocked)));
        when(passwordHasher.verify(any(), eq(DUMMY_HASH))).thenReturn(false);

        assertRefusedWithoutSession(new LoginDTO(EMAIL, PASSWORD));

        verify(passwordHasher).verify(any(), eq(DUMMY_HASH));
    }

    @Test
    @DisplayName("Should refuse a password outside the policy with the generic error")
    void shouldRefuse_whenPasswordViolatesPolicy() {
        when(userRepository.getByEmail(EMAIL)).thenReturn(Optional.of(activeUser()));

        assertRefusedWithoutSession(new LoginDTO(EMAIL, "short"));

        verify(passwordHasher, never()).verify(any(), any());
    }

    @Test
    @DisplayName("Should replace an outdated hash after a successful verification")
    void shouldRehash_whenParametersAreOutdated() {
        User user = activeUser();
        PasswordHash upgraded = PasswordHash.of("$argon2id$v=19$m=19456,t=2,p=1$c2FsdA$bmV3");
        when(userRepository.getByEmail(EMAIL)).thenReturn(Optional.of(user));
        when(passwordHasher.verify(any(), eq(STORED_HASH))).thenReturn(true);
        when(passwordHasher.needsRehash(STORED_HASH)).thenReturn(true);
        when(passwordHasher.hash(any())).thenReturn(upgraded);
        stubFailureReset();
        stubTokens();

        login().execute(new LoginDTO(EMAIL, PASSWORD));

        verify(userRepository).updatePassword(user.getIdentity().getId(), upgraded);
    }

    @Test
    @DisplayName("Should not block the login when the rehash fails")
    void shouldLogin_whenRehashFails() {
        when(userRepository.getByEmail(EMAIL)).thenReturn(Optional.of(activeUser()));
        when(passwordHasher.verify(any(), eq(STORED_HASH))).thenReturn(true);
        when(passwordHasher.needsRehash(STORED_HASH)).thenReturn(true);
        when(passwordHasher.hash(any())).thenThrow(new IllegalStateException("hasher down"));
        stubFailureReset();
        stubTokens();

        AuthTokenDTO response = login().execute(new LoginDTO(EMAIL, PASSWORD));

        assertEquals("access-token", response.accessToken());
        verify(userRepository, never()).updatePassword(any(), any());
    }

    @Test
    @DisplayName("Should propagate a token signing failure")
    void shouldPropagate_whenSigningFails() {
        when(userRepository.getByEmail(EMAIL)).thenReturn(Optional.of(activeUser()));
        when(passwordHasher.verify(any(), eq(STORED_HASH))).thenReturn(true);
        when(passwordHasher.needsRehash(STORED_HASH)).thenReturn(false);
        stubFailureReset();
        when(tokenIssuer.issueAccess(any(), any(), any())).thenThrow(new IllegalStateException("sign failure"));

        assertThrows(IllegalStateException.class, () -> login().execute(new LoginDTO(EMAIL, PASSWORD)));
    }

    @Test
    @DisplayName("Should refuse a locked account and avoid counting another failed attempt")
    void shouldRefuseWithoutCounting_whenIdentityIsLocked() {
        Identity locked = Identity.restore(
                UUID.randomUUID(),
                EMAIL,
                STORED_HASH.value(),
                IdentityStatus.ACTIVE,
                4,
                NOW.plus(30, ChronoUnit.MINUTES));
        when(userRepository.getByEmail(EMAIL)).thenReturn(Optional.of(userWith(locked)));
        when(passwordHasher.verify(any(), any())).thenReturn(true);

        assertRefusedWithoutSession(new LoginDTO(EMAIL, PASSWORD));

        verify(userRepository, never()).recordFailedLogin(any(), any());
        verify(passwordHasher).verify(any(), any());
    }
}
