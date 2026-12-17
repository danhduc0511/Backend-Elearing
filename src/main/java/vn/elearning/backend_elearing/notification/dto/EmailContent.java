package vn.elearning.backend_elearing.notification.dto;

import java.util.Map;

/** Email đã dựng xong: tiêu đề, template Thymeleaf (templates/email/) và biến cho template. */
public record EmailContent(String subject, String templateName, Map<String, Object> variables) {
}
