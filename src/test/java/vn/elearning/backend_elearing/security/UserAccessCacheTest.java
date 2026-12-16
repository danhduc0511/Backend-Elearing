package vn.elearning.backend_elearing.security;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import vn.elearning.backend_elearing.user.entity.User;
import vn.elearning.backend_elearing.user.enums.UserRole;
import vn.elearning.backend_elearing.user.enums.UserStatus;
import vn.elearning.backend_elearing.user.repository.UserRepository;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class UserAccessCacheTest {

    private final UserRepository repository = mock(UserRepository.class);
    private final MutableClock clock = new MutableClock();
    private final UserAccessCache cache = new UserAccessCache(repository, clock);

    @BeforeEach
    void setUp() {
        givenUser(UserStatus.ACTIVE, UserRole.STUDENT);
    }

    @AfterEach
    void tearDown() {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    @Test
    void activeUserWithSameRole_isAllowed() {
        assertThat(cache.isAllowed(1L, "STUDENT")).isTrue();
    }

    @Test
    void roleMismatch_isRejected() {
        assertThat(cache.isAllowed(1L, "ADMIN")).isFalse();
    }

    @Test
    void inactiveUser_isRejected() {
        givenUser(UserStatus.INACTIVE, UserRole.STUDENT);
        assertThat(cache.isAllowed(1L, "STUDENT")).isFalse();
    }

    @Test
    void missingUser_isRejected() {
        when(repository.findById(1L)).thenReturn(Optional.empty());
        assertThat(cache.isAllowed(1L, "STUDENT")).isFalse();
    }

    @Test
    void withinTtl_readsDatabaseOnce() {
        cache.isAllowed(1L, "STUDENT");
        clock.advance(UserAccessCache.TTL.minusSeconds(1));
        givenUser(UserStatus.INACTIVE, UserRole.STUDENT);

        assertThat(cache.isAllowed(1L, "STUDENT")).isTrue();
        verify(repository, times(1)).findById(1L);
    }

    @Test
    void afterTtl_reloadsFromDatabase() {
        cache.isAllowed(1L, "STUDENT");
        clock.advance(UserAccessCache.TTL);
        givenUser(UserStatus.INACTIVE, UserRole.STUDENT);

        assertThat(cache.isAllowed(1L, "STUDENT")).isFalse();
    }

    @Test
    void evictOutsideTransaction_reloadsImmediately() {
        cache.isAllowed(1L, "STUDENT");
        givenUser(UserStatus.INACTIVE, UserRole.STUDENT);

        cache.evict(1L);

        assertThat(cache.isAllowed(1L, "STUDENT")).isFalse();
    }

    @Test
    void evictInsideTransaction_waitsForCommit() {
        cache.isAllowed(1L, "STUDENT");
        givenUser(UserStatus.INACTIVE, UserRole.STUDENT);
        TransactionSynchronizationManager.initSynchronization();

        cache.evict(1L);
        assertThat(cache.isAllowed(1L, "STUDENT")).isTrue();

        TransactionSynchronizationManager.getSynchronizations().forEach(TransactionSynchronization::afterCommit);
        assertThat(cache.isAllowed(1L, "STUDENT")).isFalse();
    }

    private void givenUser(UserStatus status, UserRole role) {
        User user = User.builder().id(1L).status(status).role(role).build();
        when(repository.findById(1L)).thenReturn(Optional.of(user));
    }

    private static final class MutableClock extends Clock {
        private Instant now = Instant.parse("2026-12-16T00:00:00Z");

        void advance(Duration duration) {
            now = now.plus(duration);
        }

        @Override
        public ZoneOffset getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(java.time.ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    }
}
