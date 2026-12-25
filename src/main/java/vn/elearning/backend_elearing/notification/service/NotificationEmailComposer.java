package vn.elearning.backend_elearing.notification.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.web.util.UriUtils;
import vn.elearning.backend_elearing.notification.config.NotificationProperties;
import vn.elearning.backend_elearing.notification.dto.EmailContent;
import vn.elearning.backend_elearing.notification.dto.NotificationMessage;
import vn.elearning.backend_elearing.notification.dto.NotificationParams;
import vn.elearning.backend_elearing.user.entity.User;
import vn.elearning.backend_elearing.user.enums.UserRole;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Dựng email (tiêu đề, template, biến) cho từng loại thông báo.
 * Loại không gửi email (NEW_STUDENT, COMMENT_REPLY, LESSON_ADDED, COURSE_RATED, COMMUNITY_POST, STUDY_REMINDER) trả về rỗng.
 */
@Component
@RequiredArgsConstructor
public class NotificationEmailComposer {

    private static final ZoneId ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm · dd/MM/yyyy").withZone(ZONE);

    private final NotificationProperties properties;

    public Optional<EmailContent> compose(NotificationMessage message, User recipient) {
        Map<String, Object> vars = new HashMap<>();
        vars.put("name", recipient.getFullName());
        vars.put("email", recipient.getEmail());
        vars.put("occurredAt", TIME_FORMAT.format(message.occurredAt()));
        vars.put("supportEmail", properties.supportEmail());
        String courseTitle = orEmpty(message.param(NotificationParams.COURSE_TITLE));
        vars.put("courseTitle", courseTitle);

        return switch (message.type()) {
            case COURSE_APPROVED -> {
                vars.put("actionUrl", link("/courses/" + encode(message.param(NotificationParams.COURSE_SLUG))));
                yield content("Khóa học \"" + courseTitle + "\" đã được duyệt", "course-approved", vars);
            }
            case COURSE_REJECTED -> {
                vars.put("reason", orEmpty(message.param(NotificationParams.REASON)));
                vars.put("actionUrl", link("/teacher/courses/" + encode(message.param(NotificationParams.COURSE_ID)) + "/editor"));
                yield content("Khóa học \"" + courseTitle + "\" chưa được duyệt", "course-rejected", vars);
            }
            case COURSE_ENROLLED -> {
                vars.put("instructorName", orEmpty(message.param(NotificationParams.INSTRUCTOR_NAME)));
                vars.put("price", formatPrice(message.param(NotificationParams.PRICE)));
                vars.put("actionUrl", link("/learn/" + encode(message.param(NotificationParams.COURSE_ID))));
                yield content("Bạn đã đăng ký khóa học \"" + courseTitle + "\"", "course-enrolled", vars);
            }
            case ROLE_CHANGED -> {
                vars.put("oldRole", roleLabel(message.param(NotificationParams.OLD_ROLE)));
                vars.put("newRole", roleLabel(message.param(NotificationParams.NEW_ROLE)));
                vars.put("actionUrl", link("/login"));
                yield content("Vai trò tài khoản EduZone đã thay đổi", "role-changed", vars);
            }
            case COURSE_ANNOUNCEMENT -> {
                String title = orEmpty(message.param(NotificationParams.TITLE));
                vars.put("announcementTitle", title);
                vars.put("message", orEmpty(message.param(NotificationParams.CONTENT)));
                vars.put("instructorName", orEmpty(message.param(NotificationParams.INSTRUCTOR_NAME)));
                vars.put("actionUrl", link("/learn/" + encode(message.param(NotificationParams.COURSE_ID))));
                yield content("[" + courseTitle + "] " + title, "course-announcement", vars);
            }
            case ACCOUNT_LOCKED -> content("Tài khoản EduZone của bạn đã bị khóa", "account-locked", vars);
            case NEW_STUDENT, COMMENT_REPLY, LESSON_ADDED, COURSE_RATED, COMMUNITY_POST, STUDY_REMINDER ->
                    Optional.empty();
        };
    }

    private static Optional<EmailContent> content(String subject, String template, Map<String, Object> vars) {
        return Optional.of(new EmailContent(subject, template, Map.copyOf(vars)));
    }

    private String link(String path) {
        return properties.frontendUrl() + path;
    }

    private static String encode(String segment) {
        return UriUtils.encodePathSegment(orEmpty(segment), StandardCharsets.UTF_8);
    }

    private static String orEmpty(String value) {
        return value == null ? "" : value;
    }

    /** "499000" → "499.000 ₫"; 0 hoặc trống → "Miễn phí". */
    static String formatPrice(String raw) {
        if (raw == null || raw.isBlank()) return "Miễn phí";
        BigDecimal price;
        try {
            price = new BigDecimal(raw.trim());
        } catch (NumberFormatException e) {
            return raw;
        }
        if (price.signum() <= 0) return "Miễn phí";
        DecimalFormatSymbols symbols = new DecimalFormatSymbols();
        symbols.setGroupingSeparator('.');
        symbols.setDecimalSeparator(',');
        return new DecimalFormat("#,##0.##", symbols).format(price) + " ₫";
    }

    static String roleLabel(String role) {
        if (role == null) return "";
        try {
            return switch (UserRole.valueOf(role)) {
                case STUDENT -> "Học viên";
                case TEACHER -> "Giảng viên";
                case ADMIN -> "Quản trị viên";
            };
        } catch (IllegalArgumentException e) {
            return role;
        }
    }
}
