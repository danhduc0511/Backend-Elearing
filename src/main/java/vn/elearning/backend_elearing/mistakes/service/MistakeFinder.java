package vn.elearning.backend_elearing.mistakes.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import vn.elearning.backend_elearing.course.entity.Course;
import vn.elearning.backend_elearing.course.entity.Lesson;
import vn.elearning.backend_elearing.course.enums.EnrollmentStatus;
import vn.elearning.backend_elearing.course.repository.EnrollmentRepository;
import vn.elearning.backend_elearing.exercises.entity.ExerciseSubmission;
import vn.elearning.backend_elearing.exercises.entity.SubmissionSnapshot.SnapshotQuestion;
import vn.elearning.backend_elearing.exercises.enums.GradingStatus;
import vn.elearning.backend_elearing.exercises.enums.SubmissionStatus;
import vn.elearning.backend_elearing.exercises.repository.ExerciseSubmissionRepository;
import vn.elearning.backend_elearing.exercises.repository.QuestionRepository;
import vn.elearning.backend_elearing.mistakes.entity.PracticeSession;
import vn.elearning.backend_elearing.mistakes.enums.PracticeStatus;
import vn.elearning.backend_elearing.mistakes.repository.PracticeSessionRepository;
import vn.elearning.backend_elearing.mistakes.service.MistakeCollector.Attempt;
import vn.elearning.backend_elearing.mistakes.service.MistakeCollector.Mistake;
import vn.elearning.backend_elearing.mistakes.service.MistakeCollector.Source;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

// Đọc các lượt đã chấm của học viên rồi giao cho MistakeCollector. Không kiểm tra quyền: service gọi phải kiểm tra trước.
@Component
@RequiredArgsConstructor
public class MistakeFinder {

    private final ExerciseSubmissionRepository exerciseSubmissionRepository;
    private final PracticeSessionRepository practiceSessionRepository;
    private final QuestionRepository questionRepository;
    private final EnrollmentRepository enrollmentRepository;

    /** Kết quả gom: lỗi sai và mọi câu đã từng làm (đúng hoặc sai). */
    public record Analysis(List<Mistake> mistakes, Set<Long> attemptedQuestionIds) {
    }

    /** Lỗi sai trong một khóa, hoặc mọi khóa đang học / đã học xong khi courseId null. */
    @Transactional(readOnly = true)
    public List<Mistake> find(Long userId, Long courseId) {
        return analyze(userId, courseId).mistakes();
    }

    @Transactional(readOnly = true)
    public Analysis analyze(Long userId, Long courseId) {
        Set<Long> courseIds = courseId == null ? enrolledCourseIds(userId) : Set.of(courseId);
        if (courseIds.isEmpty()) {
            return new Analysis(List.of(), Set.of());
        }
        List<Attempt> attempts = new ArrayList<>();
        exerciseSubmissionRepository
                .findWithLessonByUser(userId, SubmissionStatus.COMPLETED, GradingStatus.GRADED).stream()
                .filter(s -> s.getSnapshot() != null && courseIds.contains(courseOf(s).getId()))
                .map(MistakeFinder::toAttempt)
                .forEach(attempts::add);
        practiceSessionRepository.findWithCourseByUser(userId, PracticeStatus.COMPLETED).stream()
                .filter(p -> p.getSnapshot() != null && courseIds.contains(p.getCourse().getId()))
                .map(MistakeFinder::toAttempt)
                .forEach(attempts::add);
        Set<Long> attempted = attempts.stream()
                .flatMap(a -> a.questions().stream())
                .map(SnapshotQuestion::questionId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        return new Analysis(MistakeCollector.collect(attempts, tagsOf(attempts)), attempted);
    }

    /** Số câu chưa sửa theo khóa, mọi khóa đang học. */
    @Transactional(readOnly = true)
    public Map<Long, Long> openCountByCourse(Long userId) {
        return MistakeCollector.openCountByCourse(find(userId, null));
    }

    private Set<Long> enrolledCourseIds(Long userId) {
        Set<Long> ids = new HashSet<>();
        for (EnrollmentStatus status : List.of(EnrollmentStatus.ACTIVE, EnrollmentStatus.COMPLETED)) {
            enrollmentRepository.findWithCourseByUser(userId, status)
                    .forEach(e -> ids.add(e.getCourseId().getId()));
        }
        return ids;
    }

    // Snapshot không lưu tag nên tra lại ngân hàng, một query cho mọi câu
    private Map<Long, String> tagsOf(List<Attempt> attempts) {
        Set<Long> questionIds = attempts.stream()
                .flatMap(a -> a.questions().stream())
                .map(SnapshotQuestion::questionId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        if (questionIds.isEmpty()) {
            return Map.of();
        }
        Map<Long, String> tags = new HashMap<>();
        questionRepository.findTagsByIds(questionIds).forEach(t -> tags.put(t.getId(), t.getTag()));
        return tags;
    }

    private static Attempt toAttempt(ExerciseSubmission submission) {
        Lesson lesson = submission.getExercise().getLesson();
        Course course = lesson.getChapter().getCourse();
        return new Attempt(Source.EXERCISE, course.getId(), course.getTitle(), lesson.getId(), lesson.getLessonName(),
                submission.getSubmittedAt(), submission.getSnapshot().questions());
    }

    private static Attempt toAttempt(PracticeSession session) {
        Course course = session.getCourse();
        return new Attempt(Source.PRACTICE, course.getId(), course.getTitle(), null, null,
                session.getSubmittedAt(), session.getSnapshot().questions());
    }

    private static Course courseOf(ExerciseSubmission submission) {
        return submission.getExercise().getLesson().getChapter().getCourse();
    }
}
