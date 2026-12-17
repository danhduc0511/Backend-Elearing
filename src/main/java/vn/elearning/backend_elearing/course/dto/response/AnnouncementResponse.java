package vn.elearning.backend_elearing.course.dto.response;

import vn.elearning.backend_elearing.course.entity.CourseAnnouncement;

import java.time.Instant;

/** Thông báo giảng viên đã gửi. Cần nạp sẵn course. */
public record AnnouncementResponse(
        Long id,
        Long courseId,
        String courseTitle,
        String title,
        String content,
        int recipientCount,
        Instant createdAt
) {
    public static AnnouncementResponse from(CourseAnnouncement a) {
        return new AnnouncementResponse(a.getId(), a.getCourse().getId(), a.getCourse().getTitle(),
                a.getTitle(), a.getContent(), a.getRecipientCount(), a.getCreatedAt());
    }
}
