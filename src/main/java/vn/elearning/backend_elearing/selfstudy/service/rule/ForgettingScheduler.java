package vn.elearning.backend_elearing.selfstudy.service.rule;

import vn.elearning.backend_elearing.selfstudy.entity.ReviewItem;
import vn.elearning.backend_elearing.selfstudy.enums.ReviewReason;
import vn.elearning.backend_elearing.selfstudy.enums.ReviewStatus;
import vn.elearning.backend_elearing.selfstudy.service.model.Attempt;
import vn.elearning.backend_elearing.selfstudy.service.model.LessonScores;
import vn.elearning.backend_elearing.selfstudy.service.model.NewItem;
import vn.elearning.backend_elearing.selfstudy.service.model.StudySnapshot;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.Set;
import java.util.stream.Collectors;

// #4 Quên kiến thức: mốc 0 sau lần nộp đầu (+1/+2/+3 ngày theo điểm), rồi mốc 1→2→3 (+7/+14/+30)
public final class ForgettingScheduler {

    public static final int LAST_STAGE = 3;
    private static final int[] INTERVALS = {0, 7, 14, 30};

    private ForgettingScheduler() {
    }

    // Số ngày hẹn mốc 0 theo tỉ lệ điểm lần nộp đầu
    public static int stageZeroDays(double ratio) {
        if (ratio < LessonScores.WEAK) {
            return 1;
        }
        return ratio < LessonScores.GOOD ? 2 : 3;
    }

    // Mốc 0 cho bài có lần nộp đã chấm đầu tiên từ `since`; bỏ bài đã từng có item ôn chống quên
    // hoặc đang có hổng nền mở (kể cả hổng nền vừa sinh trong lần đồng bộ này)
    public static List<NewItem> stageZero(StudySnapshot s, Collection<ReviewItem> items,
                                          Collection<NewItem> created, Instant since) {
        Set<Long> hadForgetting = items.stream()
                .filter(i -> i.getReason() == ReviewReason.FORGETTING)
                .map(ReviewItem::lessonId).collect(Collectors.toSet());
        Set<Long> openGap = items.stream()
                .filter(i -> i.isPending() && i.getReason() == ReviewReason.KNOWLEDGE_GAP)
                .map(ReviewItem::lessonId).collect(Collectors.toSet());
        created.stream().filter(n -> n.reason() == ReviewReason.KNOWLEDGE_GAP)
                .forEach(n -> openGap.add(n.lessonId()));

        List<NewItem> result = new ArrayList<>();
        s.getScores().lessonIds().stream().sorted().forEach(lessonId -> {
            if (!s.hasLesson(lessonId) || hadForgetting.contains(lessonId) || openGap.contains(lessonId)) {
                return;
            }
            Attempt first = s.getScores().first(lessonId).orElseThrow();
            if (first.submittedAt().isBefore(since)) {
                return;
            }
            LocalDate due = s.dateOf(first.submittedAt()).plusDays(stageZeroDays(first.ratio().getAsDouble()));
            result.add(new NewItem(lessonId, ReviewReason.FORGETTING, 0, due, null));
        });
        return result;
    }

    // Làm lại bài sau hạn: điểm bài ≥ 80% thì đóng item và sang mốc kế tiếp, chưa đạt thì hẹn lại +1 ngày
    public static List<NewItem> applyRetakes(StudySnapshot s, Collection<ReviewItem> pending) {
        List<NewItem> result = new ArrayList<>();
        for (ReviewItem item : pending) {
            if (!item.isPending() || item.getReason() != ReviewReason.FORGETTING) {
                continue;
            }
            Optional<LocalDate> lastRetake = s.getScores().attemptsOfLesson(item.lessonId()).stream()
                    .map(a -> s.dateOf(a.submittedAt()))
                    .filter(d -> !d.isBefore(item.getDueDate()))
                    .max(LocalDate::compareTo);
            if (lastRetake.isEmpty()) {
                continue;
            }
            OptionalDouble percent = s.getScores().lessonPercent(item.lessonId());
            if (percent.isPresent() && percent.getAsDouble() >= LessonScores.GOOD) {
                item.close(ReviewStatus.DONE, s.getNow());
                next(item, lastRetake.get()).ifPresent(result::add);
            } else {
                item.setDueDate(lastRetake.get().plusDays(1));
            }
        }
        return result;
    }

    // Mốc kế tiếp tính từ ngày ôn; mốc cuối thì hết
    public static Optional<NewItem> next(ReviewItem item, LocalDate reviewedOn) {
        int stage = item.getStage();
        if (stage >= LAST_STAGE) {
            return Optional.empty();
        }
        return Optional.of(new NewItem(item.lessonId(), ReviewReason.FORGETTING, stage + 1,
                reviewedOn.plusDays(INTERVALS[stage + 1]), null));
    }
}
