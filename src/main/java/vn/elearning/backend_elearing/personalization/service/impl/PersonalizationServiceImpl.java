package vn.elearning.backend_elearing.personalization.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.elearning.backend_elearing.course.entity.Course;
import vn.elearning.backend_elearing.course.entity.Lesson;
import vn.elearning.backend_elearing.exercises.entity.ExerciseSubmission;
import vn.elearning.backend_elearing.exercises.entity.SubmissionSnapshot.SnapshotQuestion;
import vn.elearning.backend_elearing.exercises.enums.GradingStatus;
import vn.elearning.backend_elearing.exercises.enums.SubmissionStatus;
import vn.elearning.backend_elearing.exercises.repository.ExerciseSubmissionRepository;
import vn.elearning.backend_elearing.exercises.repository.QuestionRepository;
import vn.elearning.backend_elearing.personalization.dto.response.WeakTopicsResponse;
import vn.elearning.backend_elearing.personalization.service.MasteryCalculator;
import vn.elearning.backend_elearing.personalization.service.MasteryCalculator.GradedAttempt;
import vn.elearning.backend_elearing.personalization.service.MasteryCalculator.MasteryReport;
import vn.elearning.backend_elearing.personalization.service.MasteryCalculator.QuestionScore;
import vn.elearning.backend_elearing.personalization.service.PersonalizationService;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class PersonalizationServiceImpl implements PersonalizationService {

    private final ExerciseSubmissionRepository exerciseSubmissionRepository;
    private final QuestionRepository questionRepository;

    @Override
    @Transactional(readOnly = true)
    public WeakTopicsResponse getWeakTopics(Long userId, Long courseId) {
        MasteryReport report = masteryReport(userId, courseId);
        return new WeakTopicsResponse(report.topics(), report.lessons());
    }

    // Đọc các lượt đã chấm, tra tag câu hỏi rồi giao cho MasteryCalculator
    MasteryReport masteryReport(Long userId, Long courseId) {
        List<ExerciseSubmission> submissions = exerciseSubmissionRepository
                .findWithLessonByUser(userId, SubmissionStatus.COMPLETED, GradingStatus.GRADED)
                .stream()
                .filter(s -> courseId == null || courseId.equals(courseOf(s).getId()))
                .filter(s -> s.getSnapshot() != null && s.getSnapshot().questions() != null)
                .toList();

        Map<Long, String> tags = tagsOf(submissions);
        List<GradedAttempt> attempts = submissions.stream()
                .map(s -> toAttempt(s, tags))
                .toList();
        return MasteryCalculator.calculate(attempts);
    }

    // Snapshot không lưu tag nên tra lại ngân hàng câu hỏi, một query cho mọi câu
    private Map<Long, String> tagsOf(List<ExerciseSubmission> submissions) {
        Set<Long> questionIds = submissions.stream()
                .flatMap(s -> s.getSnapshot().questions().stream())
                .map(SnapshotQuestion::questionId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        if (questionIds.isEmpty()) {
            return Map.of();
        }
        Map<Long, String> tags = new HashMap<>();
        questionRepository.findTagsByIds(questionIds)
                .forEach(t -> tags.put(t.getId(), t.getTag()));
        return tags;
    }

    private static GradedAttempt toAttempt(ExerciseSubmission submission, Map<Long, String> tags) {
        Lesson lesson = submission.getExercise().getLesson();
        Course course = lesson.getChapter().getCourse();
        List<QuestionScore> scores = submission.getSnapshot().questions().stream()
                .map(q -> new QuestionScore(q.questionId(), tags.get(q.questionId()),
                        earnedOf(q), q.score()))
                .toList();
        return new GradedAttempt(submission.getExercise().getId(), lesson.getId(), lesson.getLessonName(),
                course.getId(), course.getTitle(), submission.getSubmittedAt(), scores);
    }

    private static BigDecimal earnedOf(SnapshotQuestion question) {
        return question.result() == null ? null : question.result().earnedScore();
    }

    private static Course courseOf(ExerciseSubmission submission) {
        return submission.getExercise().getLesson().getChapter().getCourse();
    }
}
