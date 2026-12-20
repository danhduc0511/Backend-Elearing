package vn.elearning.backend_elearing.selfstudy.service.rule;

import vn.elearning.backend_elearing.selfstudy.entity.ReviewItem;
import vn.elearning.backend_elearing.selfstudy.enums.ReviewReason;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

// #3 Quá tải: việc đến hạn vượt daily_limit thì giữ việc ưu tiên cao cho hôm nay (mỗi khóa ít nhất 1),
// phần dư đẩy sang ngày gần nhất còn chỗ
public final class ReviewRebalancer {

    public static final int GOAL_BONUS = 5;

    private ReviewRebalancer() {
    }

    public static int basePriority(ReviewReason reason) {
        return switch (reason) {
            case KNOWLEDGE_GAP -> 30;
            case PRACTICE_GAP -> 20;
            case FORGETTING -> 10;
        };
    }

    // Ưu tiên cao trước; bằng nhau thì hạn sớm hơn (quá hạn lâu hơn), rồi tạo trước
    public static Comparator<ReviewItem> order(Set<Long> goalCourses, Function<ReviewItem, Long> courseOf) {
        Comparator<ReviewItem> byPriority = Comparator.comparingInt(
                i -> -(basePriority(i.getReason()) + (goalCourses.contains(courseOf.apply(i)) ? GOAL_BONUS : 0)));
        return byPriority
                .thenComparing(ReviewItem::getDueDate)
                .thenComparing(ReviewItem::getCreatedAt, Comparator.nullsLast(Comparator.<Instant>naturalOrder()))
                .thenComparing(ReviewItem::getId, Comparator.nullsLast(Comparator.<Long>naturalOrder()));
    }

    // Dàn lại hạn các item đang chờ; trả các item bị dời
    public static List<ReviewItem> rebalance(List<ReviewItem> pending, LocalDate today, int limit,
                                             Set<Long> goalCourses, Function<ReviewItem, Long> courseOf) {
        Comparator<ReviewItem> order = order(goalCourses, courseOf);
        List<ReviewItem> due = pending.stream()
                .filter(i -> !i.getDueDate().isAfter(today))
                .sorted(order)
                .toList();
        if (due.size() <= limit) {
            return List.of();
        }
        Set<ReviewItem> dueSet = new HashSet<>(due);
        List<ReviewItem> rest = new ArrayList<>(due);
        rest.removeAll(pick(due, limit, courseOf));

        List<ReviewItem> moved = new ArrayList<>();
        LocalDate day = today;
        while (!rest.isEmpty()) {
            day = day.plusDays(1);
            LocalDate d = day;
            long booked = pending.stream()
                    .filter(i -> !dueSet.contains(i) && d.equals(i.getDueDate()))
                    .count();
            int capacity = (int) (limit - booked);
            if (capacity <= 0) {
                continue;
            }
            List<ReviewItem> chosen = pick(rest, capacity, courseOf);
            chosen.forEach(i -> i.setDueDate(d));
            moved.addAll(chosen);
            rest.removeAll(chosen);
        }
        return moved;
    }

    // Chọn tối đa `capacity` item từ danh sách đã xếp: mỗi khóa giữ trước 1 chỗ cho item đầu của khóa đó
    // (khóa có item ưu tiên cao hơn chọn trước), chỗ còn lại lấy theo thứ tự chung
    public static List<ReviewItem> pick(List<ReviewItem> sorted, int capacity, Function<ReviewItem, Long> courseOf) {
        Map<Long, ReviewItem> firstOfCourse = new LinkedHashMap<>();
        for (ReviewItem i : sorted) {
            firstOfCourse.putIfAbsent(courseOf.apply(i), i);
        }
        Set<ReviewItem> chosen = new HashSet<>();
        for (ReviewItem i : firstOfCourse.values()) {
            if (chosen.size() >= capacity) {
                break;
            }
            chosen.add(i);
        }
        for (ReviewItem i : sorted) {
            if (chosen.size() >= capacity) {
                break;
            }
            chosen.add(i);
        }
        return sorted.stream().filter(chosen::contains).toList();
    }
}
