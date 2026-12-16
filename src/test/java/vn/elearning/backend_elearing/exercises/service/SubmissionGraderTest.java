package vn.elearning.backend_elearing.exercises.service;

import org.junit.jupiter.api.Test;
import vn.elearning.backend_elearing.ai.dto.response.EssayGrade;
import vn.elearning.backend_elearing.ai.service.EssayGradingService;
import vn.elearning.backend_elearing.exercises.dto.request.UserAnswer;
import vn.elearning.backend_elearing.exercises.entity.ExerciseSubmission;
import vn.elearning.backend_elearing.exercises.entity.SubmissionSnapshot;
import vn.elearning.backend_elearing.exercises.enums.ExerciseType;
import vn.elearning.backend_elearing.exercises.enums.GradingStatus;
import vn.elearning.backend_elearing.exercises.enums.QuestionType;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class SubmissionGraderTest {

    private static final Instant NOW = Instant.parse("2026-12-02T00:00:00Z");

    private final EssayGradingService essayGradingService = mock(EssayGradingService.class);
    private final SubmissionGrader grader = new SubmissionGrader(essayGradingService, null);

    @Test
    void choice_rightAndWrong_sumsScoreAndCountsCorrect() {
        SubmissionSnapshot snapshot = snapshot(ExerciseType.MULTIPLE_CHOICE,
                choice(1L, "2", 10L, 11L), choice(2L, "3", 20L, 21L));
        ExerciseSubmission submission = new ExerciseSubmission();

        // Câu 1 chọn đúng (10), câu 2 chọn sai (21)
        grader.grade(submission, snapshot, Map.of(
                1L, new UserAnswer("1", List.of("10"), null),
                2L, new UserAnswer("2", List.of("21"), null)), "test", NOW);

        assertThat(submission.getGradingStatus()).isEqualTo(GradingStatus.GRADED);
        assertThat(submission.getScore()).isEqualByComparingTo("2");
        assertThat(submission.getCorrectCount()).isEqualTo(1);
        assertThat(submission.getGradedAt()).isEqualTo(NOW);
        List<SubmissionSnapshot.SnapshotQuestion> graded = submission.getSnapshot().questions();
        assertThat(graded.get(0).result().correct()).isTrue();
        assertThat(graded.get(1).result().correct()).isFalse();
        assertThat(graded.get(1).answer().optionIds()).containsExactly(21L);
    }

    @Test
    void choice_blankAnswer_isWrongWithNullAnswer() {
        SubmissionSnapshot snapshot = snapshot(ExerciseType.MULTIPLE_CHOICE, choice(1L, "2", 10L, 11L));
        ExerciseSubmission submission = new ExerciseSubmission();

        grader.grade(submission, snapshot, Map.of(), "test", NOW);

        assertThat(submission.getScore()).isEqualByComparingTo("0");
        assertThat(submission.getCorrectCount()).isZero();
        assertThat(submission.getSnapshot().questions().get(0).answer()).isNull();
    }

    @Test
    void essay_scoreClampedToQuestionScore() {
        SubmissionSnapshot snapshot = snapshot(ExerciseType.ESSAY, essay(1L, "5"));
        when(essayGradingService.grade(any(), any(), any(), any()))
                .thenReturn(new EssayGrade(new BigDecimal("9"), "tốt", "ít", "thêm"));
        ExerciseSubmission submission = new ExerciseSubmission();

        grader.grade(submission, snapshot, Map.of(1L, new UserAnswer("1", null, " bài làm ")), "test", NOW);

        assertThat(submission.getGradingStatus()).isEqualTo(GradingStatus.GRADED);
        assertThat(submission.getScore()).isEqualByComparingTo("5");
        SubmissionSnapshot.SnapshotQuestion question = submission.getSnapshot().questions().get(0);
        assertThat(question.answer().text()).isEqualTo("bài làm");
        assertThat(question.result().strengths()).isEqualTo("tốt");
    }

    @Test
    void essay_aiError_marksFailedWithoutScore() {
        SubmissionSnapshot snapshot = snapshot(ExerciseType.ESSAY, essay(1L, "5"), essay(2L, "5"));
        when(essayGradingService.grade(any(), any(), any(), any())).thenThrow(new IllegalStateException("hết quota"));
        ExerciseSubmission submission = new ExerciseSubmission();

        grader.grade(submission, snapshot, Map.of(
                1L, new UserAnswer("1", null, "a"),
                2L, new UserAnswer("2", null, "b")), "test", NOW);

        assertThat(submission.getGradingStatus()).isEqualTo(GradingStatus.FAILED);
        assertThat(submission.getGradingError()).isEqualTo("IllegalStateException: hết quota");
        assertThat(submission.getScore()).isNull();
        assertThat(submission.getGradedAt()).isNull();
        // Câu trả lời vẫn được giữ để chấm lại
        assertThat(submission.getSnapshot().questions()).allSatisfy(q -> {
            assertThat(q.answer()).isNotNull();
            assertThat(q.result()).isNull();
        });
    }

    private static SubmissionSnapshot snapshot(ExerciseType type, SubmissionSnapshot.SnapshotQuestion... questions) {
        return SubmissionSnapshot.builder().exerciseType(type).questions(List.of(questions)).build();
    }

    // Lựa chọn correctId là đúng, wrongId là sai
    private static SubmissionSnapshot.SnapshotQuestion choice(Long id, String score, Long correctId, Long wrongId) {
        return SubmissionSnapshot.SnapshotQuestion.builder()
                .questionId(id).questionType(QuestionType.SINGLE_CHOICE).score(new BigDecimal(score))
                .options(List.of(
                        SubmissionSnapshot.SnapshotOption.builder().optionId(correctId).correct(true).build(),
                        SubmissionSnapshot.SnapshotOption.builder().optionId(wrongId).correct(false).build()))
                .build();
    }

    private static SubmissionSnapshot.SnapshotQuestion essay(Long id, String score) {
        return SubmissionSnapshot.SnapshotQuestion.builder()
                .questionId(id).questionType(QuestionType.ESSAY).score(new BigDecimal(score))
                .content("Đề").rubric("Rubric").options(List.of())
                .build();
    }
}
