package vn.elearning.backend_elearing.course.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import vn.elearning.backend_elearing.course.entity.Enrollment;

import java.util.List;
import java.util.Optional;

@Repository
public interface EnrollmentRepository extends JpaRepository<Enrollment, Long> {
    boolean existsByUserIdAndCourseId(Long userId, Long courseId);

    Optional<Enrollment> findByUserIdAndCourseId(Long userId, Long courseId);

    // Lấy danh sách khóa học đã đăng ký của học viên, sắp xếp mới nhất lên đầu
    List<Enrollment> findAllByUserId_IdOrderByCreatedAtDesc(Long userId);
}
