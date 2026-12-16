package vn.elearning.backend_elearing.course.entity;

import jakarta.persistence.*;
import lombok.*;
import vn.elearning.backend_elearing.comon.entity.BaseEntity;
import vn.elearning.backend_elearing.course.enums.EnrollmentStatus;
import vn.elearning.backend_elearing.user.entity.User;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "lessons_progress")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LessonProgress extends BaseEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Học viên đang học bài này
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    // Bài học đang được theo dõi tiến độ
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "lesson_id", nullable = false)
    private Lesson lesson;

    // Vị trí giây học viên đang xem dở (phục vụ video resume)
    @Column(name = "watched_seconds", nullable = false)
    @Builder.Default
    private Integer watchedSeconds = 0;

    // Trạng thái đã hoàn thành bài học hay chưa
    @Column(name = "is_completed", nullable = false)
    @Builder.Default
    private Boolean isCompleted = false;

    // Lần đầu bài chuyển sang hoàn thành; không ghi đè ở các lần lưu sau
    @Column(name = "completed_at")
    private Instant completedAt;
}
