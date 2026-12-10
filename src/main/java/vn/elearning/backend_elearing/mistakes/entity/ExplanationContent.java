package vn.elearning.backend_elearing.mistakes.entity;

// Nội dung AI giải thích một lỗi sai; lưu JSONB và cũng là kiểu structured output của LLM
public record ExplanationContent(
        String whyWrong,
        String correctReasoning,
        String keyTakeaway
) {
}
