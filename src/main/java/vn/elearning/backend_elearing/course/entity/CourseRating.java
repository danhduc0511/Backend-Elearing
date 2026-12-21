package vn.elearning.backend_elearing.course.entity;

import jakarta.persistence.*;
import lombok.*;
import vn.elearning.backend_elearing.comon.entity.BaseEntity;
import vn.elearning.backend_elearing.user.entity.User;

import java.time.Instant;

// Đánh giá khóa học của học viên: 1–5 sao, nhận xét, câu trả lời của giảng viên, cờ admin ẩn
@Entity
@Table(name = "course_ratings")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CourseRating extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "course_id", nullable = false)
    private Course course;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(name = "stars", nullable = false)
    private Integer stars;

    @Column(name = "comment", length = 1000)
    private String comment;

    @Column(name = "reply", length = 1000)
    private String reply;

    @Column(name = "replied_at")
    private Instant repliedAt;

    @Builder.Default
    @Column(name = "hidden", nullable = false)
    private boolean hidden = false;
}
