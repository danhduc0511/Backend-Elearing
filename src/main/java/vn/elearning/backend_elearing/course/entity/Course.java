package vn.elearning.backend_elearing.course.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import vn.elearning.backend_elearing.comon.entity.BaseEntity;
import vn.elearning.backend_elearing.course.enums.CourseLevel;
import vn.elearning.backend_elearing.course.enums.CourseStaus;
import vn.elearning.backend_elearing.course.enums.CourseType;
import vn.elearning.backend_elearing.user.entity.User;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "courses", uniqueConstraints = {
        @UniqueConstraint(name = "uk_courses_slug", columnNames = "slug")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Course extends BaseEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id", nullable = false, updatable = false)
    private Long id;

    @Column(name = "title", nullable = false, length = 255)
    private String title;

    @Column(name = "slug", nullable = false, length = 255)
    private String slug;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    // Yêu cầu đầu vào; rỗng nghĩa là giảng viên chưa khai
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "prerequisites", nullable = false, columnDefinition = "jsonb")
    @Builder.Default
    private List<String> prerequisites = new ArrayList<>();

    // Kết quả đạt được sau khóa học; rỗng nghĩa là giảng viên chưa khai
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "what_you_will_learn", nullable = false, columnDefinition = "jsonb")
    @Builder.Default
    private List<String> whatYouWillLearn = new ArrayList<>();

    @Column(name = "price", nullable = false, precision = 12, scale = 2)
    private BigDecimal price;

    @Column(name = "duration_hours")
    private int  durationHours;

    @Enumerated(EnumType.STRING)
    @Column(name = "course_level", nullable = false, length = 20)
    private CourseLevel courseLevel;

    @Enumerated(EnumType.STRING)
    @Column(name = "course_type", nullable = false, length = 20)
    private CourseType courseType;

    @Enumerated(EnumType.STRING)
    @Column(name = "course_staus", nullable = false, length = 20)
    private CourseStaus courseStaus;

    @Column(name = "thumbnail_url", columnDefinition = "TEXT")
    private String thumbnailUrl;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "teacher_id", nullable = false)
    private User teacher;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "category_id", nullable = false)
    private Category category;

    @OneToMany(mappedBy = "course", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id ASC")
    @Builder.Default
    private List<Chapter> chapters = new ArrayList<>();

    public boolean isTaughtBy(Long userId) {
        return userId != null && teacher != null && userId.equals(teacher.getId());
    }
}
