package vn.elearning.backend_elearing.selfstudy.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import lombok.AllArgsConstructor;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;

// Một khóa trong mục tiêu; orderIndex chỉ để sắp xếp hiển thị
@Embeddable
@Getter
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode
public class StudyGoalCourse {

    @Column(name = "course_id", nullable = false)
    private Long courseId;

    @Column(name = "order_index", nullable = false)
    private Integer orderIndex;
}
