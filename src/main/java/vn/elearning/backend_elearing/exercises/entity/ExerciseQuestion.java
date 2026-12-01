package vn.elearning.backend_elearing.exercises.entity;

import jakarta.persistence.*;
import lombok.*;
import vn.elearning.backend_elearing.comon.entity.BaseEntity;

import java.math.BigDecimal;

// Dòng nối đề – câu, kèm thứ tự và điểm của câu trong đề này
@Entity
@Table(name = "exercise_questions")
@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
@Builder
public class ExerciseQuestion extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "exercise_id", nullable = false)
    private Exercise exercise;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "question_id", nullable = false)
    private Question question;

    @Column(name = "order_index", nullable = false)
    private Integer orderIndex;

    // Điểm của câu trong đề này; mặc định lấy Question.score
    @Column(name = "score", nullable = false, precision = 6, scale = 2)
    private BigDecimal score;
}
