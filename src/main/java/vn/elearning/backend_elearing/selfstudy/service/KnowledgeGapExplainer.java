package vn.elearning.backend_elearing.selfstudy.service;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;
import vn.elearning.backend_elearing.selfstudy.entity.AiNote;

import java.util.List;
import java.util.Map;

// Gọi AI giải thích chỗ hổng kiến thức nền; AI lỗi hoặc trả rỗng thì 8403
@Component
public class KnowledgeGapExplainer {

    // Giới hạn độ dài nội dung bài gốc đưa vào prompt
    static final int MAX_CONTENT_CHARS = 3000;
    static final int MAX_DESCRIPTION_CHARS = 800;

    private final ChatClient chatClient;
    private final Resource systemPrompt;
    private final Resource userPrompt;

    public KnowledgeGapExplainer(ChatClient chatClient,
                                 @Value("classpath:prompts/knowledge-gap-system.st") Resource systemPrompt,
                                 @Value("classpath:prompts/knowledge-gap-user.st") Resource userPrompt) {
        this.chatClient = chatClient;
        this.systemPrompt = systemPrompt;
        this.userPrompt = userPrompt;
    }

    public record GapContext(String course, String rootTitle, String rootChapter, Integer rootPercent,
                             String rootDescription, String rootContent,
                             String stuckTitle, Integer stuckPercent, String stuckDescription) {
    }

    public AiNote explain(GapContext ctx) {
        AiNote note;
        try {
            note = chatClient.prompt()
                    .system(s -> s.text(systemPrompt))
                    .user(u -> u.text(userPrompt).params(params(ctx)))
                    .call()
                    .entity(AiNote.class);
        } catch (RuntimeException e) {
            throw new AppException(ErrorCode.SELF_STUDY_AI_UNAVAILABLE);
        }
        if (note == null || note.summary() == null || note.summary().isBlank()) {
            throw new AppException(ErrorCode.SELF_STUDY_AI_UNAVAILABLE);
        }
        return new AiNote(note.summary().trim(), clean(note.gaps()), clean(note.suggestions()));
    }

    static Map<String, Object> params(GapContext ctx) {
        boolean sameLesson = ctx.stuckTitle() == null;
        return Map.of(
                "course", text(ctx.course(), 200),
                "rootTitle", text(ctx.rootTitle(), 200),
                "rootChapter", text(ctx.rootChapter(), 200),
                "rootScore", percent(ctx.rootPercent()),
                "rootDescription", text(ctx.rootDescription(), MAX_DESCRIPTION_CHARS),
                "rootContent", text(ctx.rootContent(), MAX_CONTENT_CHARS),
                "stuckTitle", sameLesson ? "(chính là bài gốc)" : text(ctx.stuckTitle(), 200),
                "stuckScore", sameLesson ? percent(ctx.rootPercent()) : percent(ctx.stuckPercent()),
                "stuckDescription", sameLesson ? "(như trên)" : text(ctx.stuckDescription(), MAX_DESCRIPTION_CHARS));
    }

    private static String text(String value, int max) {
        if (value == null || value.isBlank()) {
            return "(không có)";
        }
        String v = value.strip();
        return v.length() <= max ? v : v.substring(0, max) + "…";
    }

    private static String percent(Integer p) {
        return p == null ? "chưa có điểm" : p + "%";
    }

    private static List<String> clean(List<String> list) {
        return list == null ? List.of() : list.stream()
                .filter(s -> s != null && !s.isBlank())
                .map(String::strip)
                .toList();
    }
}
