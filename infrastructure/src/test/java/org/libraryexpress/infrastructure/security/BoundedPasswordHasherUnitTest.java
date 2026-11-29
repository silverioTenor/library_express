package org.libraryexpress.infrastructure.security;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.libraryexpress.domain.identity.security.PasswordHasher;
import org.libraryexpress.domain.identity.valueobject.PasswordHash;
import org.libraryexpress.domain.identity.valueobject.PlainPassword;
import org.libraryexpress.infrastructure.UnitTest;
import org.libraryexpress.infrastructure.exception.InfrastructureErrorType;
import org.libraryexpress.infrastructure.exception.InfrastructureException;

@UnitTest
@DisplayName("BoundedPasswordHasher - Unit Test")
class BoundedPasswordHasherUnitTest {

    private static final PlainPassword PASSWORD = PlainPassword.of("N0tCommon-LongPassword!2026");
    private static final PasswordHash HASH = PasswordHash.of("$argon2id$v=19$m=19456,t=2,p=1$c2FsdA$aGFzaA");

    private final PasswordHasher delegate = mock(PasswordHasher.class);

    @Test
    @DisplayName("Should delegate hash, verify and needsRehash when a slot is free")
    void shouldDelegate_whenSlotIsFree() {
        when(delegate.hash(PASSWORD)).thenReturn(HASH);
        when(delegate.verify(PASSWORD, HASH)).thenReturn(true);
        when(delegate.needsRehash(HASH)).thenReturn(true);
        BoundedPasswordHasher bounded = new BoundedPasswordHasher(delegate, 1, Duration.ofMillis(100));

        assertSame(HASH, bounded.hash(PASSWORD));
        assertTrue(bounded.verify(PASSWORD, HASH));
        assertTrue(bounded.needsRehash(HASH));
    }

    @Test
    @DisplayName("Should fail with service unavailable when no slot is free within the timeout")
    void shouldFail_whenSaturated() throws Exception {
        CountDownLatch entered = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        when(delegate.verify(any(), any())).thenAnswer(invocation -> {
            entered.countDown();
            release.await(5, TimeUnit.SECONDS);
            return true;
        });
        BoundedPasswordHasher bounded = new BoundedPasswordHasher(delegate, 1, Duration.ofMillis(50));
        ExecutorService executor = Executors.newSingleThreadExecutor();

        try {
            Future<Boolean> first = executor.submit(() -> bounded.verify(PASSWORD, HASH));
            assertTrue(entered.await(2, TimeUnit.SECONDS));

            InfrastructureException thrown =
                    assertThrows(InfrastructureException.class, () -> bounded.verify(PASSWORD, HASH));

            assertEquals(InfrastructureErrorType.SERVICE_UNAVAILABLE, thrown.getErrorType());
            release.countDown();
            assertTrue(first.get(2, TimeUnit.SECONDS));
        } finally {
            release.countDown();
            executor.shutdownNow();
        }
    }

    @Test
    @DisplayName("Should release the slot when the delegate fails")
    void shouldReleaseSlot_whenDelegateFails() {
        when(delegate.verify(any(), any()))
                .thenThrow(new IllegalStateException("boom"))
                .thenReturn(true);
        BoundedPasswordHasher bounded = new BoundedPasswordHasher(delegate, 1, Duration.ofMillis(50));

        assertThrows(IllegalStateException.class, () -> bounded.verify(PASSWORD, HASH));
        assertTrue(bounded.verify(PASSWORD, HASH));
    }

    @Test
    @DisplayName("Should never run more computations than the limit")
    void shouldRespectConcurrencyLimit() throws Exception {
        AtomicInteger active = new AtomicInteger();
        AtomicInteger peak = new AtomicInteger();
        when(delegate.verify(any(), any())).thenAnswer(invocation -> {
            peak.accumulateAndGet(active.incrementAndGet(), Math::max);
            Thread.sleep(30);
            active.decrementAndGet();
            return true;
        });
        BoundedPasswordHasher bounded = new BoundedPasswordHasher(delegate, 2, Duration.ofSeconds(5));

        try (ExecutorService executor = Executors.newFixedThreadPool(6)) {
            List<Future<Boolean>> results = new ArrayList<>();
            for (int i = 0; i < 6; i++) {
                results.add(executor.submit(() -> bounded.verify(PASSWORD, HASH)));
            }
            for (Future<Boolean> result : results) {
                assertTrue(result.get(5, TimeUnit.SECONDS));
            }
        }

        assertTrue(peak.get() <= 2);
    }

    @Test
    @DisplayName("Should keep the interrupt flag and fail with service unavailable when interrupted")
    void shouldFail_whenInterrupted() {
        BoundedPasswordHasher bounded = new BoundedPasswordHasher(delegate, 1, Duration.ofMillis(50));

        Thread.currentThread().interrupt();
        InfrastructureException thrown =
                assertThrows(InfrastructureException.class, () -> bounded.verify(PASSWORD, HASH));

        assertEquals(InfrastructureErrorType.SERVICE_UNAVAILABLE, thrown.getErrorType());
        assertTrue(Thread.interrupted()); // also clears the flag for the next tests
    }

    @Test
    @DisplayName("Should reject an invalid configuration")
    void shouldReject_whenConfigurationIsInvalid() {
        assertThrows(IllegalArgumentException.class, () -> new BoundedPasswordHasher(delegate, 0, Duration.ZERO));
        assertThrows(
                IllegalArgumentException.class, () -> new BoundedPasswordHasher(delegate, 1, Duration.ofMillis(-1)));
        assertThrows(IllegalArgumentException.class, () -> new BoundedPasswordHasher(delegate, 1, null));
    }
}
