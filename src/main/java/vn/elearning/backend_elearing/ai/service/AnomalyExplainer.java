package vn.elearning.backend_elearing.ai.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;
import vn.elearning.backend_elearing.ai.dto.response.AnomalyVerdict;
import vn.elearning.backend_elearing.audit.anomaly.AnomalyGroup;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;

import java.time.Duration;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Gọi AI xếp mức độ và giải thích các nhóm bất thường.
 * Chỉ gửi số liệu tổng hợp: email, IP, detail và userAgent không ra khỏi hệ thống,
 * và người ngoài không chèn được câu lệnh vào prompt qua các trường đó.
 */
@Slf4j
@Component
public class AnomalyExplainer {

    static final int MAX_ATTEMPTS = 2;
    private static final DateTimeFormatter TIME =
            DateTimeFormatter.ofPattern("HH:mm").withZone(ZoneId.of("Asia/Ho_Chi_Minh"));

    private final ChatClient chatClient;
    private final Resource systemPrompt;
    private final Resource userPrompt;

    public AnomalyExplainer(ChatClient chatClient,
                            @Value("classpath:prompts/anomaly-system.st") Resource systemPrompt,
                            @Value("classpath:prompts/anomaly-user.st") Resource userPrompt) {
        this.chatClient = chatClient;
        this.systemPrompt = systemPrompt;
        this.userPrompt = userPrompt;
    }

    // Bọc danh sách vì schema JSON của nhà cung cấp cần gốc là object
    public record Verdicts(List<AnomalyVerdict> verdicts) {
    }

    /** Trả nhận định theo đúng thứ tự groups; thiếu nhóm nào sau 2 lần gọi thì báo 9004. */
    public List<AnomalyVerdict> explain(List<AnomalyGroup> groups) {
        String candidates = describe(groups);
        for (int attempt = 1; attempt <= MAX_ATTEMPTS; attempt++) {
            try {
                List<AnomalyVerdict> ordered = match(groups.size(), chatClient.prompt()
                        .system(s -> s.text(systemPrompt))
                        .user(u -> u.text(userPrompt).params(Map.of("candidates", candidates)))
                        .call()
                        .entity(Verdicts.class));
                if (ordered != null) {
                    return ordered;
                }
                log.warn("AI phân tích nhật ký trả thiếu nhóm (lần {})", attempt);
            } catch (RuntimeException e) {
                log.warn("AI phân tích nhật ký lỗi (lần {}): {}", attempt, e.getMessage());
            }
        }
        throw new AppException(ErrorCode.ANOMALY_AI_UNAVAILABLE);
    }

    // Ghép theo mã C1..Cn, bỏ mã lạ; thiếu nhóm hoặc lời trống thì null
    private static List<AnomalyVerdict> match(int size, Verdicts answer) {
        if (answer == null || answer.verdicts() == null) {
            return null;
        }
        Map<String, AnomalyVerdict> byId = new HashMap<>();
        for (AnomalyVerdict v : answer.verdicts()) {
            if (v != null && v.candidateId() != null && v.severity() != null
                    && hasText(v.reason()) && hasText(v.recommendation())) {
                byId.putIfAbsent(v.candidateId().strip(), new AnomalyVerdict(v.candidateId(), v.severity(),
                        v.reason().strip(), v.recommendation().strip()));
            }
        }
        List<AnomalyVerdict> ordered = new ArrayList<>();
        for (int i = 1; i <= size; i++) {
            AnomalyVerdict v = byId.get("C" + i);
            if (v == null) {
                return null;
            }
            ordered.add(v);
        }
        return ordered;
    }

    static String describe(List<AnomalyGroup> groups) {
        StringBuilder text = new StringBuilder();
        for (int i = 0; i < groups.size(); i++) {
            text.append("C").append(i + 1).append(": ").append(describe(groups.get(i))).append("\n");
        }
        return text.toString();
    }

    // Không gửi tên loại tiếng Anh: AI hay chép lại vào lời giải thích
    private static String describe(AnomalyGroup g) {
        String when = "bắt đầu lúc " + TIME.format(g.startedAt()) + ", kéo dài "
                + Duration.between(g.startedAt(), g.endedAt()).toSeconds() + " giây";
        return switch (g.type()) {
            case BRUTE_FORCE -> g.count() + " lần đăng nhập sai vào một tài khoản"
                    + (g.actorId() == null ? " không có trong hệ thống" : "") + "; từ " + g.ipCount() + " IP; " + when
                    + "; đăng nhập đúng sau đó: " + yesNo(g.loginSucceeded())
                    + "; đổi mật khẩu sau khi đăng nhập đúng: " + yesNo(g.passwordChangedAfter());
            case CREDENTIAL_STUFFING -> "một IP đăng nhập sai " + g.count() + " lần vào "
                    + g.emailCount() + " tài khoản khác nhau; " + when
                    + "; có tài khoản đăng nhập đúng từ IP này sau đó: " + yesNo(g.loginSucceeded());
            case MASS_ADMIN_ACTION -> "một tài khoản quản trị viên thực hiện "
                    + g.count() + " thao tác xóa hoặc khóa; " + when
                    + "; IP chưa từng thấy ở tài khoản này: " + yesNo(g.newIp());
        };
    }

    private static String yesNo(boolean value) {
        return value ? "có" : "không";
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }
}
