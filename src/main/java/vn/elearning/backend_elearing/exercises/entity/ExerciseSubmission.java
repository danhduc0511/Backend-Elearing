package vn.elearning.backend_elearing.exercises.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import vn.elearning.backend_elearing.comon.entity.BaseEntity;
import vn.elearning.backend_elearing.exercises.enums.GradingStatus;
import vn.elearning.backend_elearing.exercises.enums.SubmissionStatus;
import vn.elearning.backend_elearing.user.entity.User;

import java.math.BigDecimal;
import java.time.Instant;

// Một lượt làm bài của học viên
@Entity
@Table(name = "exercise_submissions")
@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
@Builder
public class ExerciseSubmission extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "exercise_id", nullable = false)
    private Exercise exercise;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private SubmissionStatus status;

    // Null khi chưa nộp
    @Enumerated(EnumType.STRING)
    @Column(name = "grading_status", length = 20)
    private GradingStatus gradingStatus;

    @Column(name = "started_at", nullable = false)
    private Instant startedAt;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "submitted_at")
    private Instant submittedAt;

    @Column(name = "graded_at")
    private Instant gradedAt;

    @Column(name = "score", precision = 8, scale = 2)
    private BigDecimal score;

    // Chép từ đề lúc bắt đầu
    @Column(name = "max_score", nullable = false, precision = 8, scale = 2)
    private BigDecimal maxScore;

    @Column(name = "total_questions", nullable = false)
    private Integer totalQuestions;

    @Column(name = "correct_count")
    private Integer correctCount;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "snapshot", nullable = false, columnDefinition = "jsonb")
    private SubmissionSnapshot snapshot;

    // Chỉ lưu nội bộ, không trả cho client
    @Column(name = "grading_error", columnDefinition = "TEXT")
    private String gradingError;
}
