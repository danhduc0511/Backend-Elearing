package vn.elearning.backend_elearing.exercises.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.BatchSize;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import vn.elearning.backend_elearing.comon.entity.BaseEntity;
import vn.elearning.backend_elearing.course.entity.Course;
import vn.elearning.backend_elearing.course.entity.Lesson;
import vn.elearning.backend_elearing.exercises.enums.Difficulty;
import vn.elearning.backend_elearing.exercises.enums.QuestionType;
import vn.elearning.backend_elearing.user.entity.User;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

// Câu hỏi trong ngân hàng của khóa học; đề nối tới câu qua ExerciseQuestion (nhiều–nhiều)
@Entity
@Table(name = "questions")
@BatchSize(size = 50)
@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
@Builder
public class Question extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "course_id", nullable = false)
    private Course course;

    // Bài học trong khóa mà câu thuộc về; null là chưa gắn bài
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "lesson_id")
    private Lesson lesson;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "created_by", nullable = false)
    private User createdBy;

    @Enumerated(EnumType.STRING)
    @Column(name = "question_type", nullable = false, length = 20)
    private QuestionType questionType;

    @Column(name = "content", nullable = false, columnDefinition = "TEXT")
    private String content;

    // Điểm mặc định khi đưa câu vào đề; mỗi đề có điểm riêng ở ExerciseQuestion
    @Column(name = "score", nullable = false, precision = 6, scale = 2)
    private BigDecimal score;

    @Enumerated(EnumType.STRING)
    @Column(name = "difficulty", nullable = false, length = 10)
    private Difficulty difficulty;

    // Chủ đề tự do để lọc, có thể null
    @Column(name = "tag", length = 100)
    private String tag;

    // Giải thích đáp án, null với câu tự luận
    @Column(name = "explanation", columnDefinition = "TEXT")
    private String explanation;

    // Hướng dẫn chấm, bắt buộc với câu tự luận
    @Column(name = "rubric", columnDefinition = "TEXT")
    private String rubric;

    // Xóa mềm: khác null nghĩa là đã xóa khỏi ngân hàng; đề đang chứa câu vẫn dùng được
    @Column(name = "deleted_at")
    private Instant deletedAt;

    @OneToMany(mappedBy = "question", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("orderIndex ASC")
    @BatchSize(size = 50)
    @Builder.Default
    private List<Option> options = new ArrayList<>();

    // Chỉ câu CODE: ngôn ngữ, code khởi đầu, lời giải mẫu, SQL setup, giới hạn thời gian
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "code_config", columnDefinition = "jsonb")
    private CodeConfig codeConfig;

    @OneToMany(mappedBy = "question", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("orderIndex ASC")
    @BatchSize(size = 50)
    @Builder.Default
    private List<QuestionTestCase> testCases = new ArrayList<>();
}
