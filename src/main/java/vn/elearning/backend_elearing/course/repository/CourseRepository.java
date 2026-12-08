package vn.elearning.backend_elearing.course.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import vn.elearning.backend_elearing.course.entity.Course;
import vn.elearning.backend_elearing.course.enums.CourseStaus;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface CourseRepository extends JpaRepository<Course,Long> {
    Page<Course> findByCourseStaus(CourseStaus courseStaus, Pageable pageable);
    long countByCourseStaus(CourseStaus courseStaus);
    Optional<Course> findBySlugAndCourseStaus(String slug, CourseStaus courseStaus);

    // Khóa học do giảng viên tạo (mọi trạng thái), nạp sẵn danh mục để tránh N+1
    @EntityGraph(attributePaths = "category")
    Page<Course> findByTeacherId(Long teacherId, Pageable pageable);

    // Đếm số khóa học theo từng giảng viên: mỗi phần tử là [teacherId, count]
    @Query("SELECT c.teacher.id, COUNT(c) FROM Course c WHERE c.teacher.id IN :teacherIds GROUP BY c.teacher.id")
    List<Object[]> countGroupByTeacherIds(@Param("teacherIds") Collection<Long> teacherIds);
}
