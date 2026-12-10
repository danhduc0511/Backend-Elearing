package vn.elearning.backend_elearing.mistakes.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import vn.elearning.backend_elearing.comon.entity.BaseEntity;
import vn.elearning.backend_elearing.exercises.entity.Question;

// Cache giải thích AI theo (câu hỏi, tập đáp án đã chọn), dùng chung mọi học viên
@Entity
@Table(name = "mistake_explanations")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MistakeExplanation extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "question_id", nullable = false)
    private Question question;

    // Id các đáp án đã chọn, tăng dần, nối bằng "-"; bỏ trống là "none"
    @Column(name = "answer_key", nullable = false, length = 500)
    private String answerKey;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "content", nullable = false, columnDefinition = "jsonb")
    private ExplanationContent content;
}
