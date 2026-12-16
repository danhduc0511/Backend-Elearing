package vn.elearning.backend_elearing.exercises.entity;

import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;
import vn.elearning.backend_elearing.exercises.entity.SubmissionSnapshot.SnapshotAnswer;
import vn.elearning.backend_elearing.exercises.entity.SubmissionSnapshot.SnapshotCode;
import vn.elearning.backend_elearing.exercises.entity.SubmissionSnapshot.SnapshotQuestion;
import vn.elearning.backend_elearing.exercises.entity.SubmissionSnapshot.SnapshotResult;
import vn.elearning.backend_elearing.exercises.entity.SubmissionSnapshot.SnapshotTestCase;
import vn.elearning.backend_elearing.exercises.entity.SubmissionSnapshot.SnapshotTestResult;
import vn.elearning.backend_elearing.exercises.enums.CodeLanguage;
import vn.elearning.backend_elearing.exercises.enums.ExerciseType;
import vn.elearning.backend_elearing.exercises.enums.QuestionType;
import vn.elearning.backend_elearing.exercises.enums.RunStatus;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

// Snapshot lưu JSONB: bản cũ (chưa có trường code) vẫn đọc được, bản có câu CODE ghi/đọc đủ trường
class SubmissionSnapshotJsonTest {

    private final JsonMapper mapper = JsonMapper.builder().build();

    @Test
    void oldSnapshotWithoutCodeFields_stillReads() {
        String json = """
                {"title": "Đề cũ", "maxScore": 1.00, "exerciseType": "MULTIPLE_CHOICE",
                 "questions": [{"score": 1.00, "answer": {"text": null, "optionIds": [259]},
                   "result": {"correct": true, "strengths": null, "weaknesses": null, "earnedScore": 1.00, "improvements": null},
                   "rubric": null, "content": "Câu 1", "options": [], "orderIndex": 1, "questionId": 5,
                   "explanation": null, "questionType": "SINGLE_CHOICE"}]}
                """;

        SnapshotQuestion question = mapper.readValue(json, SubmissionSnapshot.class).questions().getFirst();

        assertThat(question.code()).isNull();
        assertThat(question.answer().optionIds()).containsExactly(259L);
        assertThat(question.answer().sourceCode()).isNull();
        assertThat(question.result().correct()).isTrue();
        assertThat(question.result().testResults()).isNull();
    }

    @Test
    void codeQuestion_roundTrips() {
        SnapshotQuestion question = SnapshotQuestion.builder()
                .questionId(9L).orderIndex(1).content("Tổng hai số").questionType(QuestionType.CODE)
                .score(new BigDecimal("10.00"))
                .code(SnapshotCode.builder()
                        .languages(List.of(CodeLanguage.PYTHON, CodeLanguage.CPP))
                        .starterCode(Map.of(CodeLanguage.PYTHON, "a, b = map(int, input().split())\n"))
                        .timeLimitMs(2000)
                        .testCases(List.of(new SnapshotTestCase(1, "1 2", "3", true), new SnapshotTestCase(2, "5 5", "10", false)))
                        .build())
                .answer(new SnapshotAnswer(null, null, CodeLanguage.PYTHON, "print(3)"))
                .result(new SnapshotResult(false, new BigDecimal("5.00"), null, null, null, 1, 2,
                        List.of(new SnapshotTestResult(1, RunStatus.ACCEPTED, "3\n", ""),
                                new SnapshotTestResult(2, RunStatus.WRONG_ANSWER, "3\n", ""))))
                .build();
        SubmissionSnapshot snapshot = SubmissionSnapshot.builder()
                .title("Đề code").exerciseType(ExerciseType.CODING).questions(List.of(question)).build();

        SubmissionSnapshot read = mapper.readValue(mapper.writeValueAsString(snapshot), SubmissionSnapshot.class);

        assertThat(read).isEqualTo(snapshot);
    }
}
