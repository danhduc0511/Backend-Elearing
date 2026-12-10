package vn.elearning.backend_elearing.personalization.enums;

// Loại gợi ý "nên làm gì tiếp", kèm điểm gốc để xếp hạng
public enum NextStepType {
    REVIEW(100),
    FIX_MISTAKES(90),
    CONTINUE(80),
    NEXT_LESSON(60),
    SKIP_TEST(55),
    PRACTICE(40);

    private final int basePriority;

    NextStepType(int basePriority) {
        this.basePriority = basePriority;
    }

    public int basePriority() {
        return basePriority;
    }
}
