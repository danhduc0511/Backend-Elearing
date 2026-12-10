package vn.elearning.backend_elearing.skiptests.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import vn.elearning.backend_elearing.comon.entity.BaseEntity;
import vn.elearning.backend_elearing.course.entity.Lesson;
import vn.elearning.backend_elearing.exercises.entity.SubmissionSnapshot;
import vn.elearning.backend_elearing.skiptests.enums.SkipTestStatus;
import vn.elearning.backend_elearing.user.entity.User;

import java.time.Instant;

// Một lượt kiểm tra vượt của một bài học; snapshot cùng dạng lượt làm bài nên chấm và hiển thị dùng lại được
@Entity
@Table(name = "skip_tests")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SkipTest extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "lesson_id", nullable = false)
    private Lesson lesson;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private SkipTestStatus status;

    // Chứa cả đáp án đúng nên chỉ dùng nội bộ
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "snapshot", nullable = false, columnDefinition = "jsonb")
    private SubmissionSnapshot snapshot;

    @Column(name = "total_questions", nullable = false)
    private Integer totalQuestions;

    // Null tới khi nộp
    @Column(name = "correct_count")
    private Integer correctCount;

    @Column(name = "started_at", nullable = false)
    private Instant startedAt;

    @Column(name = "submitted_at")
    private Instant submittedAt;
}
