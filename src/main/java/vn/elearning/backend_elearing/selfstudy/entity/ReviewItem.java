package vn.elearning.backend_elearing.selfstudy.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;
import vn.elearning.backend_elearing.course.entity.Lesson;
import vn.elearning.backend_elearing.selfstudy.enums.ReviewReason;
import vn.elearning.backend_elearing.selfstudy.enums.ReviewStatus;

import java.time.Instant;
import java.time.LocalDate;

// Một việc cần làm / cần ôn của học viên, gắn một bài học và một lý do
@Entity
@Table(name = "review_items")
@EntityListeners(AuditingEntityListener.class)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReviewItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "lesson_id", nullable = false)
    private Lesson lesson;

    @Enumerated(EnumType.STRING)
    @Column(name = "reason", nullable = false, length = 20)
    private ReviewReason reason;

    // Mốc ôn chống quên 0–3; lý do khác luôn 0
    @Column(name = "stage", nullable = false)
    @Builder.Default
    private Short stage = 0;

    @Column(name = "due_date", nullable = false)
    private LocalDate dueDate;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 10)
    @Builder.Default
    private ReviewStatus status = ReviewStatus.PENDING;

    // Bài đang làm kém khiến phát hiện hổng nền (chỉ KNOWLEDGE_GAP)
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "source_lesson_id")
    private Lesson sourceLesson;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "ai_note", columnDefinition = "jsonb")
    private AiNote aiNote;

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "done_at")
    private Instant doneAt;

    public Long lessonId() {
        return lesson.getId();
    }

    public boolean isPending() {
        return status == ReviewStatus.PENDING;
    }

    // Đóng item: DONE hoặc SKIPPED, ghi thời điểm
    public void close(ReviewStatus newStatus, Instant at) {
        this.status = newStatus;
        this.doneAt = at;
    }
}
