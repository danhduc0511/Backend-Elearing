package vn.elearning.backend_elearing.ai.service.impl;

import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.converter.BeanOutputConverter;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import vn.elearning.backend_elearing.ai.dto.request.CourseAssistantChatRequest;
import vn.elearning.backend_elearing.ai.dto.response.CourseAssistantAnswer;
import vn.elearning.backend_elearing.ai.dto.response.CourseAssistantChatResponse;
import vn.elearning.backend_elearing.ai.dto.response.CourseAssistantChatResponse.CourseCard;
import vn.elearning.backend_elearing.ai.dto.response.CourseAssistantStarterResponse;
import vn.elearning.backend_elearing.ai.service.CourseAssistantService;
import vn.elearning.backend_elearing.ai.tool.CourseAssistantTools;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;
import vn.elearning.backend_elearing.course.entity.Course;
import vn.elearning.backend_elearing.course.enums.EnrollmentStatus;
import vn.elearning.backend_elearing.course.repository.CourseRepository;
import vn.elearning.backend_elearing.course.repository.EnrollmentRepository;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Slf4j
@Service
public class CourseAssistantServiceImpl implements CourseAssistantService {

    static final String GREETING =
            "Chào bạn! Mình là trợ lý tìm khóa học. Bạn muốn học gì, hoặc cần mình gợi ý từ những khóa bạn đang học?";
    static final List<String> DEFAULT_QUICK_REPLIES = List.of("Gợi ý khóa học cho mình", "Tìm khóa miễn phí");
    static final int MAX_QUICK_REPLIES = 4;
    static final int MAX_QUICK_REPLY_LENGTH = 60;
    static final int MAX_CARDS = 3;
    static final int MAX_ATTEMPTS = 3;
    static final double RETRY_TEMPERATURE = 0.7;
    // Nhãn dòng tên khóa trong lịch sử; prompt course-assistant-system.st nhắc đúng nhãn này
    static final String SHOWN_COURSES_LABEL = "Khóa đã hiện thẻ";
    private static final Pattern LEAKED_FIELDS =
            Pattern.compile("\\n\\s*(\\*\\*)?\"?(quickReplies|picks|Gợi ý trả lời nhanh|" + SHOWN_COURSES_LABEL + ")",
                    Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    private static final Pattern REPLY_LABEL =
            Pattern.compile("(?is)\"?reply\"?\\s*:\\s*\"?(.*?)\"?,?");
    private static final BeanOutputConverter<CourseAssistantAnswer> ANSWER_CONVERTER =
            new BeanOutputConverter<>(CourseAssistantAnswer.class);

    private final ChatClient chatClient;
    private final CourseAssistantTools tools;
    private final CourseRepository courseRepository;
    private final EnrollmentRepository enrollmentRepository;
    private final Resource systemPrompt;
    private final Resource formatSystemPrompt;
    private final Resource formatUserPrompt;

    public CourseAssistantServiceImpl(ChatClient chatClient,
                                      CourseAssistantTools tools,
                                      CourseRepository courseRepository,
                                      EnrollmentRepository enrollmentRepository,
                                      @Value("classpath:prompts/course-assistant-system.st") Resource systemPrompt,
                                      @Value("classpath:prompts/course-assistant-format-system.st") Resource formatSystemPrompt,
                                      @Value("classpath:prompts/course-assistant-format-user.st") Resource formatUserPrompt) {
        this.chatClient = chatClient;
        this.tools = tools;
        this.courseRepository = courseRepository;
        this.enrollmentRepository = enrollmentRepository;
        this.systemPrompt = systemPrompt;
        this.formatSystemPrompt = formatSystemPrompt;
        this.formatUserPrompt = formatUserPrompt;
    }

    // 2 nút cố định + danh mục: ưu tiên danh mục khóa đang học, sau đó danh mục có khóa đã xuất bản
    @Override
    public CourseAssistantStarterResponse starter(Long userId) {
        Set<String> categories = new LinkedHashSet<>();
        enrollmentRepository.findWithCourseByUser(userId, EnrollmentStatus.ACTIVE)
                .forEach(e -> categories.add(e.getCourseId().getCategory().getTitle()));
        categories.addAll(courseRepository.findPublishedCategoryTitles());

        List<String> chips = new ArrayList<>(DEFAULT_QUICK_REPLIES);
        categories.stream()
                .limit(MAX_QUICK_REPLIES - DEFAULT_QUICK_REPLIES.size())
                .map(title -> "Khóa " + title)
                .forEach(chips::add);
        return new CourseAssistantStarterResponse(GREETING, chips);
    }

    @Override
    public CourseAssistantChatResponse chat(Long userId, CourseAssistantChatRequest request) {
        CourseAssistantAnswer answer = callAi(userId, request);
        return new CourseAssistantChatResponse(
                answer.reply().trim(),
                cleanQuickReplies(answer.quickReplies()),
                buildCards(userId, answer.picks()));
    }

    // Câu hỏi và lịch sử đưa vào dạng Message (không qua template) để ký tự < > của học viên không bị hiểu là biến
    private CourseAssistantAnswer callAi(Long userId, CourseAssistantChatRequest request) {
        List<Message> messages = new ArrayList<>();
        request.historyOrEmpty().forEach(turn -> messages.add(toMessage(turn)));
        messages.add(new UserMessage(request.message().trim()));

        // Không dùng entity(): Groq cấm JSON mode khi có tool. Model trả lời qua tool "answer" (returnDirect)
        List<CourseAssistantTools.CourseHit> found = Collections.synchronizedList(new ArrayList<>());
        String content = null;
        for (int attempt = 1; content == null; attempt++) {
            found.clear();
            // Lần thử lại tăng temperature: temperature thấp thì model lặp lại đúng lời gọi tool lỗi
            OpenAiChatOptions.Builder options = OpenAiChatOptions.builder();
            if (attempt > 1) {
                options.temperature(RETRY_TEMPERATURE);
            }
            try {
                content = chatClient.prompt()
                        .system(systemPrompt)
                        .messages(messages)
                        .options(options)
                        .tools(tools)
                        .toolContext(Map.<String, Object>of(CourseAssistantTools.USER_ID, userId,
                                CourseAssistantTools.FOUND_COURSES, found))
                        .call()
                        .content();
            } catch (RuntimeException e) {
                // gpt-oss đôi khi sinh tham số tool sai JSON (Groq trả 400, lỗi nhanh): thử lại
                log.warn("Trợ lý AI tìm khóa học lỗi (lần {}): {}", attempt, e.getMessage());
                if (attempt >= MAX_ATTEMPTS) {
                    throw new AppException(ErrorCode.COURSE_ASSISTANT_AI_UNAVAILABLE);
                }
            }
        }
        if (content == null || content.isBlank()) {
            log.warn("Trợ lý AI tìm khóa học trả lời rỗng");
            throw new AppException(ErrorCode.COURSE_ASSISTANT_AI_UNAVAILABLE);
        }
        CourseAssistantAnswer answer = tryParse(content);
        if (answer == null) {
            // Model quên gọi tool "answer" mà trả lời chữ thường: chuyển sang JSON bằng một lượt không có tool
            log.info("Trợ lý AI trả lời chữ thường, chuyển sang JSON");
            answer = formatPlainAnswer(content, found);
        }
        if (answer.reply() == null || answer.reply().isBlank()) {
            log.warn("Trợ lý AI tìm khóa học trả lời rỗng");
            throw new AppException(ErrorCode.COURSE_ASSISTANT_AI_UNAVAILABLE);
        }
        return answer;
    }

    // Kết quả tool "answer" là JSON; không phải JSON thì trả null
    static CourseAssistantAnswer tryParse(String content) {
        try {
            return ANSWER_CONVERTER.convert(content);
        } catch (RuntimeException e) {
            return null;
        }
    }

    // Lượt không có tool nên bật được JSON mode của Groq (entity); lỗi thì dùng chữ thường đã cắt phần thừa
    private CourseAssistantAnswer formatPlainAnswer(String text, List<CourseAssistantTools.CourseHit> found) {
        String courses;
        synchronized (found) {
            courses = found.stream()
                    .map(h -> h.id() + " | " + h.title())
                    .distinct()
                    .collect(Collectors.joining("\n"));
        }
        String candidates = courses.isEmpty() ? "(không có)" : courses;
        try {
            FormattedAnswer formatted = chatClient.prompt()
                    .system(formatSystemPrompt)
                    .user(u -> u.text(formatUserPrompt).params(Map.of("answer", text, "courses", candidates)))
                    .call()
                    .entity(FormattedAnswer.class);
            if (formatted != null && formatted.reply() != null && !formatted.reply().isBlank()) {
                return formatted.toAnswer();
            }
        } catch (RuntimeException e) {
            log.warn("Không chuyển được câu trả lời chữ thường sang JSON: {}", e.getMessage());
        }
        return new CourseAssistantAnswer(stripLeakedFields(text), List.of(), List.of());
    }

    // Schema cho JSON mode của Groq: courseId dạng chuỗi vì Groq từ chối "format": "int64" của kiểu Long
    record FormattedAnswer(String reply, List<String> quickReplies, List<FormattedPick> picks) {

        record FormattedPick(String courseId, String reason) {
        }

        CourseAssistantAnswer toAnswer() {
            List<CourseAssistantAnswer.Pick> converted = picks == null ? List.of() : picks.stream()
                    .filter(Objects::nonNull)
                    .map(p -> new CourseAssistantAnswer.Pick(parseId(p.courseId()), p.reason()))
                    .filter(p -> p.courseId() != null)
                    .toList();
            return new CourseAssistantAnswer(reply, quickReplies, converted);
        }

        private static Long parseId(String id) {
            try {
                return id == null ? null : Long.valueOf(id.trim());
            } catch (NumberFormatException e) {
                return null;
            }
        }
    }

    // Model trả lời chữ thường đôi khi chép cả "quickReplies: [...]" vào lời đáp: cắt bỏ phần đó
    static String stripLeakedFields(String text) {
        Matcher m = LEAKED_FIELDS.matcher(text);
        String cut = (m.find() ? text.substring(0, m.start()) : text).strip();
        // Dạng `reply: "..."`: bỏ nhãn và dấu ngoặc kép bao ngoài
        Matcher label = REPLY_LABEL.matcher(cut);
        return label.matches() ? label.group(1).strip() : cut;
    }

    private static Message toMessage(CourseAssistantChatRequest.ChatTurn turn) {
        return switch (turn.role()) {
            case USER -> new UserMessage(turn.content());
            case ASSISTANT -> new AssistantMessage(turn.content() + shownCourses(turn.courseTitles()));
        };
    }

    // Lời đáp cũ không nêu tên khóa trên thẻ: nối thêm để AI hiểu "khóa thứ hai", "khóa đó"
    private static String shownCourses(List<String> titles) {
        if (titles == null || titles.isEmpty()) {
            return "";
        }
        StringBuilder line = new StringBuilder("\n").append(SHOWN_COURSES_LABEL).append(':');
        for (int i = 0; i < titles.size(); i++) {
            line.append(i == 0 ? " " : "; ").append(i + 1).append(". ")
                    .append(titles.get(i).strip().replaceAll("\\s+", " "));
        }
        return line.toString();
    }

    static List<String> cleanQuickReplies(List<String> quickReplies) {
        if (quickReplies == null) {
            return List.of();
        }
        return quickReplies.stream()
                .filter(Objects::nonNull)
                .map(String::trim)
                .filter(s -> !s.isEmpty() && s.length() <= MAX_QUICK_REPLY_LENGTH)
                .distinct()
                .limit(MAX_QUICK_REPLIES)
                .toList();
    }

    // Thẻ lấy từ DB theo thứ tự AI chọn; bỏ id bịa, chưa xuất bản hoặc học viên đã đăng ký
    private List<CourseCard> buildCards(Long userId, List<CourseAssistantAnswer.Pick> picks) {
        if (picks == null || picks.isEmpty()) {
            return List.of();
        }
        Map<Long, String> reasons = new LinkedHashMap<>();
        picks.stream()
                .filter(p -> p != null && p.courseId() != null)
                .forEach(p -> reasons.putIfAbsent(p.courseId(), p.reason()));
        if (reasons.isEmpty()) {
            return List.of();
        }
        Map<Long, Course> found = courseRepository.findRecommendable(reasons.keySet(), userId).stream()
                .collect(Collectors.toMap(Course::getId, Function.identity()));
        return reasons.entrySet().stream()
                .filter(e -> found.containsKey(e.getKey()))
                .limit(MAX_CARDS)
                .map(e -> toCard(found.get(e.getKey()), e.getValue()))
                .toList();
    }

    private static CourseCard toCard(Course c, String reason) {
        return new CourseCard(c.getId(), c.getSlug(), c.getTitle(), c.getThumbnailUrl(), c.getPrice(),
                c.getCourseLevel(), c.getCategory().getTitle(), c.getTeacher().getFullName(),
                c.getDurationHours(), reason == null ? null : reason.trim());
    }
}
