package vn.elearning.backend_elearing.personalization.entity;

import java.util.List;

// Nội dung lời khuyên AI, lưu JSONB trong learning_advices.content và cũng là kiểu structured output của LLM
public record AdviceContent(
        String summary,
        List<String> strengths,
        List<String> weakTopics,
        List<String> weeklyPlan,
        List<String> tips
) {
}
