package vn.elearning.backend_elearing.course.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import vn.elearning.backend_elearing.course.entity.Course;
import vn.elearning.backend_elearing.course.enums.CourseStaus;

import java.util.Optional;

@Repository
public interface CourseRepository extends JpaRepository<Course,Long> {
    Page<Course> findByCourseStaus(CourseStaus courseStaus, Pageable pageable);
    Optional<Course> findBySlugAndCourseStaus(String slug, CourseStaus courseStaus);

    // Khóa học do giảng viên tạo (mọi trạng thái), nạp sẵn danh mục để tránh N+1
    @EntityGraph(attributePaths = "category")
    Page<Course> findByTeacherId(Long teacherId, Pageable pageable);
}
