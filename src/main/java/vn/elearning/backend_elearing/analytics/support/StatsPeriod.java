package vn.elearning.backend_elearing.analytics.support;

import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Kỳ thống kê: {@code days} ngày gần nhất tính cả hôm nay (giờ Việt Nam) và kỳ trước liền kề.
 * Mốc thời gian là nửa mở [start, end).
 */
public record StatsPeriod(int days, LocalDate from, LocalDate to,
                          Instant start, Instant end, Instant previousStart) {

    public static final ZoneId ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    public static final int DEFAULT_DAYS = 30;
    private static final Set<Integer> ALLOWED_DAYS = Set.of(7, 30, 90);

    // days phải là 7, 30 hoặc 90 (INVALID_REQUEST)
    public static StatsPeriod of(int days, Clock clock) {
        if (!ALLOWED_DAYS.contains(days)) {
            throw new AppException(ErrorCode.INVALID_REQUEST);
        }
        LocalDate to = LocalDate.now(clock.withZone(ZONE));
        LocalDate from = to.minusDays(days - 1L);
        return new StatsPeriod(days, from, to, startOf(from), startOf(to.plusDays(1)), startOf(from.minusDays(days)));
    }

    // Đầu ngày theo giờ Việt Nam
    public static Instant startOf(LocalDate date) {
        return date.atStartOfDay(ZONE).toInstant();
    }

    // Mọi ngày của kỳ này, cũ trước
    public List<LocalDate> dates() {
        List<LocalDate> dates = new ArrayList<>(days);
        for (LocalDate date = from; !date.isAfter(to); date = date.plusDays(1)) {
            dates.add(date);
        }
        return dates;
    }
}
