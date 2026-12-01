package vn.elearning.backend_elearing.exercises.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.BatchSize;
import vn.elearning.backend_elearing.comon.entity.BaseEntity;
import vn.elearning.backend_elearing.course.entity.Lesson;
import vn.elearning.backend_elearing.exercises.enums.Difficulty;
import vn.elearning.backend_elearing.exercises.enums.ExerciseStatus;
import vn.elearning.backend_elearing.exercises.enums.ExerciseType;
import vn.elearning.backend_elearing.user.entity.User;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "exercises")
@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
@Builder
public class Exercise extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "lesson_id", nullable = false)
    private Lesson lesson;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "created_by", nullable = false)
    private User createdBy;

    @Column(name = "title", nullable = false)
    private String title;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(name = "exercise_type", nullable = false, length = 20)
    private ExerciseType exerciseType;

    @Enumerated(EnumType.STRING)
    @Column(name = "difficulty", nullable = false, length = 10)
    private Difficulty difficulty;

    // Thời gian làm bài, đơn vị phút
    @Column(name = "time_limit", nullable = false)
    private Integer timeLimit;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    @Builder.Default
    private ExerciseStatus status = ExerciseStatus.DRAFT;

    // Tổng điểm các câu, do backend tính
    @Column(name = "max_score", nullable = false, precision = 8, scale = 2)
    private BigDecimal maxScore;

    // Các câu của đề theo thứ tự; câu nằm ở ngân hàng, đề chỉ giữ dòng nối
    @OneToMany(mappedBy = "exercise", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("orderIndex ASC")
    @BatchSize(size = 50)
    @Builder.Default
    private List<ExerciseQuestion> exerciseQuestions = new ArrayList<>();
}
