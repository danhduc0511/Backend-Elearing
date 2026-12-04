package vn.elearning.backend_elearing.personalization.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import vn.elearning.backend_elearing.comon.entity.BaseEntity;
import vn.elearning.backend_elearing.course.entity.Course;
import vn.elearning.backend_elearing.user.entity.User;

// Một lời khuyên AI đã sinh; course null là lời khuyên chung cho mọi khóa
@Entity
@Table(name = "learning_advices")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LearningAdvice extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "course_id")
    private Course course;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "content", nullable = false, columnDefinition = "jsonb")
    private AdviceContent content;
}
