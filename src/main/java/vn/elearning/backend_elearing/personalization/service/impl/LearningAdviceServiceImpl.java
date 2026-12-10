package vn.elearning.backend_elearing.personalization.service.impl;

import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;
import vn.elearning.backend_elearing.course.repository.CourseRepository;
import vn.elearning.backend_elearing.personalization.dto.response.AdviceResponse;
import vn.elearning.backend_elearing.personalization.entity.AdviceContent;
import vn.elearning.backend_elearing.personalization.entity.LearningAdvice;
import vn.elearning.backend_elearing.personalization.enums.NextStepType;
import vn.elearning.backend_elearing.personalization.repository.LearningAdviceRepository;
import vn.elearning.backend_elearing.personalization.service.LearningAdviceService;
import vn.elearning.backend_elearing.personalization.service.LearningSnapshot;
import vn.elearning.backend_elearing.personalization.service.NextStepPlanner.NextStep;
import vn.elearning.backend_elearing.personalization.service.PersonalizationService;
import vn.elearning.backend_elearing.user.repository.UserRepository;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

// Lời khuyên AI: tổng hợp số liệu → gọi LLM → lưu lại dùng trong 24h.
// Không mở transaction quanh lời gọi LLM để không giữ kết nối DB lâu.
@Slf4j
@Service
public class LearningAdviceServiceImpl implements LearningAdviceService {

    static final Duration CACHE_TTL = Duration.ofHours(24);
    static final String NONE = "(không có)";

    private final PersonalizationService personalizationService;
    private final LearningAdviceRepository learningAdviceRepository;
    private final UserRepository userRepository;
    private final CourseRepository courseRepository;
    private final ChatClient chatClient;
    private final Resource systemPrompt;
    private final Resource userPrompt;
    private final Clock clock;

    public LearningAdviceServiceImpl(PersonalizationService personalizationService,
                                     LearningAdviceRepository learningAdviceRepository,
                                     UserRepository userRepository,
                                     CourseRepository courseRepository,
                                     ChatClient chatClient,
                                     @Value("classpath:prompts/learning-advice-system.st") Resource systemPrompt,
                                     @Value("classpath:prompts/learning-advice-user.st") Resource userPrompt,
                                     Clock clock) {
        this.personalizationService = personalizationService;
        this.learningAdviceRepository = learningAdviceRepository;
        this.userRepository = userRepository;
        this.courseRepository = courseRepository;
        this.chatClient = chatClient;
        this.systemPrompt = systemPrompt;
        this.userPrompt = userPrompt;
        this.clock = clock;
    }

    @Override
    public AdviceResponse getAdvice(Long userId, Long courseId, boolean refresh) {
        // Tính trước để kiểm tra khóa tồn tại và đã enroll, kể cả khi trả bản đã lưu
        LearningSnapshot snapshot = personalizationService.getLearningSnapshot(userId, courseId);
        Instant now = clock.instant();

        if (!refresh) {
            Optional<LearningAdvice> cached = latest(userId, courseId)
                    .filter(a -> a.getCreatedAt() != null && a.getCreatedAt().isAfter(now.minus(CACHE_TTL)));
            if (cached.isPresent()) {
                return new AdviceResponse(courseId, cached.get().getContent(), cached.get().getCreatedAt(), true);
            }
        }

        // Chưa học gì thì không cần gọi AI, cũng không lưu
        if (!snapshot.hasActivity()) {
            return new AdviceResponse(courseId, starterAdvice(snapshot), now, false);
        }

        AdviceContent content = callAi(snapshot);
        LearningAdvice saved = learningAdviceRepository.save(LearningAdvice.builder()
                .user(userRepository.getReferenceById(userId))
                .course(courseId == null ? null : courseRepository.getReferenceById(courseId))
                .content(content)
                .build());
        Instant generatedAt = saved.getCreatedAt() == null ? now : saved.getCreatedAt();
        return new AdviceResponse(courseId, content, generatedAt, false);
    }

    private Optional<LearningAdvice> latest(Long userId, Long courseId) {
        return courseId == null
                ? learningAdviceRepository.findFirstByUser_IdAndCourseIsNullOrderByCreatedAtDesc(userId)
                : learningAdviceRepository.findFirstByUser_IdAndCourse_IdOrderByCreatedAtDesc(userId, courseId);
    }

    private AdviceContent callAi(LearningSnapshot snapshot) {
        AdviceContent content;
        try {
            content = chatClient.prompt()
                    .system(s -> s.text(systemPrompt))
                    .user(u -> u.text(userPrompt).params(promptParams(snapshot)))
                    .call()
                    .entity(AdviceContent.class);
        } catch (RuntimeException e) {
            log.warn("Không tạo được lời khuyên AI: {}", e.getMessage());
            throw new AppException(ErrorCode.ADVICE_AI_UNAVAILABLE);
        }
        if (content == null || content.summary() == null || content.summary().isBlank()) {
            log.warn("AI trả lời khuyên rỗng");
            throw new AppException(ErrorCode.ADVICE_AI_UNAVAILABLE);
        }
        return new AdviceContent(content.summary(), orEmpty(content.strengths()), orEmpty(content.weakTopics()),
                orEmpty(content.weeklyPlan()), orEmpty(content.tips()));
    }

    // Chỉ số liệu tổng hợp; không có email, họ tên hay nội dung bài làm
    static Map<String, Object> promptParams(LearningSnapshot s) {
        String scope = s.courseId() == null ? "Mọi khóa đang học"
                : s.courses().stream().findFirst().map(c -> "Khóa \"" + c.title() + "\"").orElse(NONE);
        String weeklyGoal = "đã xong " + s.weeklyGoal().completed() + "/" + s.weeklyGoal().goal()
                + " bài trong tuần này";
        return Map.of(
                "scope", scope,
                "targetLevel", s.targetLevel().name(),
                "weeklyGoal", weeklyGoal,
                "courses", lines(s.courses(), c -> "- " + c.title() + ": xong " + c.completedLessons() + "/"
                        + c.totalLessons() + " bài, đang học dở " + (c.startedLessons() - c.completedLessons())),
                "topics", lines(s.topics(), t -> "- " + t.tag() + " (khóa " + t.courseTitle() + "): "
                        + percent(t.ratio()) + "%, " + t.questionCount() + " câu, mức " + t.level()),
                "lessons", lines(s.lessons(), l -> "- " + l.lessonName() + " (khóa " + l.courseTitle() + "): "
                        + percent(l.ratio()) + "%, " + l.questionCount() + " câu, mức " + l.level()),
                "nextSteps", lines(s.nextSteps(), LearningAdviceServiceImpl::describe));
    }

    private static String describe(NextStep step) {
        String target = switch (step.type()) {
            case PRACTICE -> "bài tập \"" + step.exerciseTitle() + "\" của bài " + step.lessonName();
            case FIX_MISTAKES -> "các câu đã làm sai";
            default -> "bài " + step.lessonName();
        };
        return "- " + label(step.type()) + " " + target + " (khóa " + step.courseTitle() + "): " + step.reason();
    }

    private static String label(NextStepType type) {
        return switch (type) {
            case REVIEW -> "Ôn lại";
            case FIX_MISTAKES -> "Sửa lỗi sai:";
            case CONTINUE -> "Học tiếp";
            case NEXT_LESSON -> "Học mới";
            case SKIP_TEST -> "Kiểm tra vượt";
            case PRACTICE -> "Làm";
        };
    }

    // Lời khuyên mặc định khi chưa có dữ liệu
    static AdviceContent starterAdvice(LearningSnapshot s) {
        String firstStep = s.nextSteps().stream().findFirst()
                .map(step -> "Bắt đầu với bài \"" + step.lessonName() + "\" của khóa \"" + step.courseTitle() + "\"")
                .orElse("Đăng ký một khóa học phù hợp rồi bắt đầu từ bài đầu tiên");
        return new AdviceContent(
                "Bạn chưa bắt đầu học nên hệ thống chưa có đủ dữ liệu để nhận xét. Hãy bắt đầu từ bài đầu tiên.",
                List.of(),
                List.of(),
                List.of(firstStep, "Hoàn thành " + s.weeklyGoal().goal() + " bài trong tuần này theo mục tiêu đã đặt"),
                List.of("Học đều mỗi ngày một ít thay vì dồn vào cuối tuần",
                        "Làm bài tập ngay sau khi học xong mỗi bài để nhớ lâu hơn"));
    }

    private static <T> String lines(List<T> items, Function<T, String> format) {
        return items.isEmpty() ? NONE : items.stream().map(format).collect(Collectors.joining("\n"));
    }

    private static long percent(double ratio) {
        return Math.round(ratio * 100);
    }

    private static List<String> orEmpty(List<String> list) {
        return list == null ? List.of() : list;
    }
}
