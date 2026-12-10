package vn.elearning.backend_elearing.mistakes;

import vn.elearning.backend_elearing.exercises.entity.SubmissionSnapshot.SnapshotAnswer;
import vn.elearning.backend_elearing.exercises.entity.SubmissionSnapshot.SnapshotOption;
import vn.elearning.backend_elearing.exercises.entity.SubmissionSnapshot.SnapshotQuestion;
import vn.elearning.backend_elearing.exercises.entity.SubmissionSnapshot.SnapshotResult;
import vn.elearning.backend_elearing.exercises.enums.QuestionType;

import java.math.BigDecimal;
import java.util.List;

// Dựng nhanh câu trong snapshot cho test. Câu trắc nghiệm có 2 lựa chọn: id*10+1 (đúng), id*10+2 (sai).
public final class MistakeFixtures {

    private MistakeFixtures() {
    }

    public static SnapshotQuestion choice(long id, Boolean correct) {
        long right = id * 10 + 1;
        long wrong = id * 10 + 2;
        SnapshotAnswer answer = correct == null ? null
                : SnapshotAnswer.builder().optionIds(List.of(correct ? right : wrong)).build();
        SnapshotResult result = correct == null ? null : SnapshotResult.builder()
                .correct(correct)
                .earnedScore(correct ? BigDecimal.ONE : BigDecimal.ZERO)
                .build();
        return SnapshotQuestion.builder()
                .questionId(id)
                .orderIndex(1)
                .content("Câu " + id)
                .questionType(QuestionType.SINGLE_CHOICE)
                .score(BigDecimal.ONE)
                .explanation("Giải thích " + id)
                .options(List.of(
                        SnapshotOption.builder().optionId(right).orderIndex(1).content("Đúng").correct(true).build(),
                        SnapshotOption.builder().optionId(wrong).orderIndex(2).content("Sai").correct(false).build()))
                .answer(answer)
                .result(result)
                .build();
    }

    public static SnapshotQuestion essay(long id, String earned, String max) {
        return SnapshotQuestion.builder()
                .questionId(id)
                .orderIndex(1)
                .content("Tự luận " + id)
                .questionType(QuestionType.ESSAY)
                .score(new BigDecimal(max))
                .answer(SnapshotAnswer.builder().text("bài làm").build())
                .result(earned == null ? null
                        : SnapshotResult.builder().earnedScore(new BigDecimal(earned)).weaknesses("Thiếu ý").build())
                .build();
    }
}
