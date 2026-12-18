package vn.elearning.backend_elearing.personalization.entity;

import jakarta.persistence.*;
import lombok.*;
import vn.elearning.backend_elearing.comon.entity.BaseEntity;
import vn.elearning.backend_elearing.course.entity.Course;
import vn.elearning.backend_elearing.course.enums.CourseLevel;
import vn.elearning.backend_elearing.user.entity.User;

import java.util.HashSet;
import java.util.Set;

// Hồ sơ học tập người học tự khai: trình độ mục tiêu, số bài mỗi tuần, danh mục quan tâm
@Entity
@Table(name = "learning_profiles")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LearningProfile extends BaseEntity {

    public static final CourseLevel DEFAULT_LEVEL = CourseLevel.BEGINNER;
    public static final int DEFAULT_WEEKLY_GOAL = 5;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false, unique = true)
    private User user;

    @Enumerated(EnumType.STRING)
    @Column(name = "target_level", nullable = false, length = 20)
    @Builder.Default
    private CourseLevel targetLevel = DEFAULT_LEVEL;

    @Column(name = "weekly_lesson_goal", nullable = false)
    @Builder.Default
    private Integer weeklyLessonGoal = DEFAULT_WEEKLY_GOAL;

    // Khóa đang học muốn tập trung; rỗng là mọi khóa đang học
    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(name = "learning_profile_courses",
            joinColumns = @JoinColumn(name = "profile_id"),
            inverseJoinColumns = @JoinColumn(name = "course_id"))
    @Builder.Default
    private Set<Course> focusCourses = new HashSet<>();
}
