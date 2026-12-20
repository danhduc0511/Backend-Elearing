package vn.elearning.backend_elearing.selfstudy.entity;

import java.util.List;

// Lời AI giải thích chỗ hổng kiến thức nền, lưu JSONB trong review_items.ai_note
public record AiNote(String summary, List<String> gaps, List<String> suggestions) {
}
