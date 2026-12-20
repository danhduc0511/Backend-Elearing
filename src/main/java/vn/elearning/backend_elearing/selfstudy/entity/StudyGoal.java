package vn.elearning.backend_elearing.selfstudy.entity;

import jakarta.persistence.*;
import lombok.*;
import vn.elearning.backend_elearing.comon.entity.BaseEntity;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

// Mục tiêu học tập của học viên, mỗi học viên tối đa một mục tiêu
@Entity
@Table(name = "study_goals")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class StudyGoal extends BaseEntity {

    public static final int DEFAULT_DAILY_LIMIT = 5;
    public static final int MAX_COURSES = 5;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false, unique = true)
    private Long userId;

    @Column(name = "skill_name", nullable = false, length = 100)
    private String skillName;

    @Column(name = "target_date")
    private LocalDate targetDate;

    @Column(name = "daily_limit", nullable = false)
    @Builder.Default
    private Integer dailyLimit = DEFAULT_DAILY_LIMIT;

    // Mốc tính kế hoạch đều: đặt lại khi đổi khóa hoặc ngày đích
    @Column(name = "plan_start_date", nullable = false)
    private LocalDate planStartDate;

    @Column(name = "plan_start_completed", nullable = false)
    @Builder.Default
    private Integer planStartCompleted = 0;

    @Column(name = "last_synced_at")
    private Instant lastSyncedAt;

    // Khóa trong mục tiêu theo thứ tự hiển thị
    @ElementCollection
    @CollectionTable(name = "study_goal_courses", joinColumns = @JoinColumn(name = "goal_id"))
    @OrderBy("orderIndex")
    @Builder.Default
    private List<StudyGoalCourse> courses = new ArrayList<>();
}
