package vn.elearning.backend_elearing.security;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import vn.elearning.backend_elearing.user.enums.UserRole;
import vn.elearning.backend_elearing.user.enums.UserStatus;
import vn.elearning.backend_elearing.user.repository.UserRepository;

import java.time.Clock;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Nhớ trạng thái và vai trò của user trong 60 giây để không phải đọc DB ở mọi request.
 * App chạy một instance nên giữ trong bộ nhớ là đủ.
 */
@Component
public class UserAccessCache implements UserAccessChecker {

    static final Duration TTL = Duration.ofSeconds(60);

    private final UserRepository userRepository;
    private final Clock clock;
    private final Map<Long, Entry> entries = new ConcurrentHashMap<>();

    // User đã bị xóa khỏi DB được nhớ là status = null để token của họ bị từ chối
    record Entry(UserStatus status, UserRole role, long loadedAtMs) {
    }

    @Autowired
    public UserAccessCache(UserRepository userRepository) {
        this(userRepository, Clock.systemUTC());
    }

    UserAccessCache(UserRepository userRepository, Clock clock) {
        this.userRepository = userRepository;
        this.clock = clock;
    }

    @Override
    public boolean isAllowed(Long userId, String role) {
        Entry entry = entries.compute(userId, (id, old) ->
                old != null && clock.millis() - old.loadedAtMs() < TTL.toMillis() ? old : load(id));
        return entry.status() == UserStatus.ACTIVE
                && entry.role() != null
                && entry.role().name().equals(role);
    }

    /**
     * Đang trong transaction thì chỉ xóa sau khi commit, để lần đọc kế tiếp thấy dữ liệu mới.
     */
    @Override
    public void evict(Long userId) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    entries.remove(userId);
                }
            });
        } else {
            entries.remove(userId);
        }
    }

    private Entry load(Long userId) {
        long now = clock.millis();
        return userRepository.findById(userId)
                .map(user -> new Entry(user.getStatus(), user.getRole(), now))
                .orElse(new Entry(null, null, now));
    }
}
