package vn.elearning.backend_elearing.skiptests.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import vn.elearning.backend_elearing.exercises.enums.ExerciseStatus;
import vn.elearning.backend_elearing.exercises.enums.QuestionType;
import vn.elearning.backend_elearing.exercises.repository.QuestionRepository;
import vn.elearning.backend_elearing.skiptests.enums.SkipTestStatus;
import vn.elearning.backend_elearing.skiptests.repository.SkipTestRepository;
import vn.elearning.backend_elearing.skiptests.service.SkipTestRules.Availability;

import java.time.Clock;
import java.time.Instant;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Đọc DB để tính trạng thái kiểm tra vượt cho nhiều bài cùng lúc (3 query, không theo từng bài).
 * Dùng cho lộ trình / bước tiếp theo và cho màn hình một bài.
 */
@Component
@RequiredArgsConstructor
public class SkipTestFinder {

    public static final Set<QuestionType> CHOICE_TYPES = Set.of(QuestionType.SINGLE_CHOICE, QuestionType.MULTIPLE_CHOICE);

    private final SkipTestRepository skipTestRepository;
    private final QuestionRepository questionRepository;
    private final Clock clock;

    /** Bài đã chứng minh thành thạo (có lượt PASSED) trong các bài cho trước */
    public Set<Long> provenLessonIds(Long userId, Collection<Long> lessonIds) {
        if (lessonIds.isEmpty()) {
            return Set.of();
        }
        return new HashSet<>(skipTestRepository.findLessonIdsByStatus(userId, lessonIds, SkipTestStatus.PASSED));
    }

    /**
     * @param doneLessonIds bài đã học xong (lesson_progress hoàn thành)
     * @return trạng thái theo lessonId, giữ thứ tự của lessonIds
     */
    public Map<Long, Availability> availability(Long userId, Collection<Long> lessonIds, Set<Long> doneLessonIds) {
        Map<Long, Availability> result = new LinkedHashMap<>();
        if (lessonIds.isEmpty()) {
            return result;
        }
        Map<Long, Long> counts = questionRepository
                .countChoiceQuestionsByLessons(lessonIds, ExerciseStatus.PUBLISHED, CHOICE_TYPES).stream()
                .collect(Collectors.toMap(QuestionRepository.LessonQuestionCount::getLessonId,
                        QuestionRepository.LessonQuestionCount::getQuestionCount));
        Set<Long> proven = provenLessonIds(userId, lessonIds);
        Map<Long, Instant> lastFailed = skipTestRepository
                .findLastSubmittedByLessons(userId, lessonIds, SkipTestStatus.FAILED).stream()
                .collect(Collectors.toMap(SkipTestRepository.LastSubmitted::getLessonId,
                        SkipTestRepository.LastSubmitted::getSubmittedAt));
        Instant now = clock.instant();
        for (Long lessonId : lessonIds) {
            result.put(lessonId, SkipTestRules.evaluate(doneLessonIds.contains(lessonId), proven.contains(lessonId),
                    counts.getOrDefault(lessonId, 0L), lastFailed.get(lessonId), now));
        }
        return result;
    }
}
