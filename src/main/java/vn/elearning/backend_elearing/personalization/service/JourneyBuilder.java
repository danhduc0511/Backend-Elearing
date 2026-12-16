package vn.elearning.backend_elearing.personalization.service;

import vn.elearning.backend_elearing.personalization.dto.response.JourneyResponse;
import vn.elearning.backend_elearing.personalization.dto.response.JourneyResponse.Event;
import vn.elearning.backend_elearing.personalization.dto.response.JourneyResponse.Summary;
import vn.elearning.backend_elearing.personalization.enums.JourneyEventType;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Dựng dòng thời gian từ dữ liệu sẵn có (không đọc DB, không có bảng sự kiện).
 * Chương / khóa hoàn thành khi mọi bài đã hoàn thành (bài chỉ chứng minh không tính, giống % lộ trình).
 */
public final class JourneyBuilder {

    // Cùng thời điểm thì mốc lớn đứng trên
    private static final List<JourneyEventType> TIE_ORDER = List.of(
            JourneyEventType.COURSE_COMPLETED, JourneyEventType.CHAPTER_COMPLETED,
            JourneyEventType.LESSON_COMPLETED, JourneyEventType.SKIP_TEST_PASSED,
            JourneyEventType.EXERCISE_PASSED, JourneyEventType.ENROLLED);

    private JourneyBuilder() {
    }

    public record LessonRef(Long lessonId, String lessonName, Long chapterId, String chapterName) {
    }

    // Lượt đạt đầu tiên của một bài tập
    public record ExercisePass(Long exerciseId, Long lessonId, String title, BigDecimal score, BigDecimal maxScore,
                               Instant at) {
    }

    // Lượt kiểm tra vượt đạt đầu tiên của một bài
    public record SkipPass(Long lessonId, Integer correctCount, Integer totalQuestions, Instant at) {
    }

    /**
     * @param lessons     bài theo thứ tự lộ trình
     * @param completions lessonId → thời điểm hoàn thành (chỉ bài đã hoàn thành)
     */
    public static JourneyResponse build(String courseTitle, Instant enrolledAt, List<LessonRef> lessons,
                                        Map<Long, Instant> completions, List<ExercisePass> exercisePasses,
                                        List<SkipPass> skipPasses, int limit) {
        Map<Long, LessonRef> byId = new LinkedHashMap<>();
        Map<Long, List<LessonRef>> byChapter = new LinkedHashMap<>();
        for (LessonRef l : lessons) {
            byId.put(l.lessonId(), l);
            byChapter.computeIfAbsent(l.chapterId(), id -> new ArrayList<>()).add(l);
        }

        List<Event> events = new ArrayList<>();
        events.add(new Event(JourneyEventType.ENROLLED, enrolledAt, null, null, null, courseTitle, null, null));

        int lessonsCompleted = 0;
        for (LessonRef l : lessons) {
            Instant at = completions.get(l.lessonId());
            if (completions.containsKey(l.lessonId())) {
                lessonsCompleted++;
                events.add(new Event(JourneyEventType.LESSON_COMPLETED, at, l.chapterId(), l.lessonId(), null,
                        l.lessonName(), null, null));
            }
        }

        int chaptersCompleted = 0;
        for (List<LessonRef> chapterLessons : byChapter.values()) {
            Optional<Instant> done = completedAt(chapterLessons, completions);
            if (done.isPresent()) {
                chaptersCompleted++;
                LessonRef first = chapterLessons.get(0);
                events.add(new Event(JourneyEventType.CHAPTER_COMPLETED, done.get(), first.chapterId(), null, null,
                        first.chapterName(), null, null));
            }
        }
        completedAt(lessons, completions).ifPresent(at -> events.add(
                new Event(JourneyEventType.COURSE_COMPLETED, at, null, null, null, courseTitle, null, null)));

        int exercisesPassed = 0;
        for (ExercisePass p : exercisePasses) {
            LessonRef l = byId.get(p.lessonId());
            if (l == null) {
                continue;
            }
            exercisesPassed++;
            events.add(new Event(JourneyEventType.EXERCISE_PASSED, p.at(), l.chapterId(), l.lessonId(),
                    p.exerciseId(), p.title(), p.score(), p.maxScore()));
        }

        int lessonsProven = 0;
        for (SkipPass p : skipPasses) {
            LessonRef l = byId.get(p.lessonId());
            if (l == null) {
                continue;
            }
            lessonsProven++;
            events.add(new Event(JourneyEventType.SKIP_TEST_PASSED, p.at(), l.chapterId(), l.lessonId(), null,
                    l.lessonName(), decimal(p.correctCount()), decimal(p.totalQuestions())));
        }

        List<Event> sorted = events.stream()
                .sorted(Comparator.comparing(Event::at, Comparator.nullsLast(Comparator.reverseOrder()))
                        .thenComparing(e -> TIE_ORDER.indexOf(e.type())))
                .limit(Math.max(0, limit))
                .toList();
        return new JourneyResponse(
                new Summary(lessonsCompleted, exercisesPassed, chaptersCompleted, lessonsProven), sorted);
    }

    // Mọi bài đã hoàn thành → thời điểm muộn nhất; nhóm rỗng hoặc còn bài chưa xong → rỗng
    private static Optional<Instant> completedAt(List<LessonRef> group, Map<Long, Instant> completions) {
        if (group.isEmpty() || !group.stream().allMatch(l -> completions.containsKey(l.lessonId()))) {
            return Optional.empty();
        }
        return group.stream()
                .map(l -> completions.get(l.lessonId()))
                .filter(Objects::nonNull)
                .max(Comparator.naturalOrder());
    }

    private static BigDecimal decimal(Integer value) {
        return value == null ? null : BigDecimal.valueOf(value);
    }
}
