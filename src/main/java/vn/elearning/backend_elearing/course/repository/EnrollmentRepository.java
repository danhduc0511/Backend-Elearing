package vn.elearning.backend_elearing.course.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import vn.elearning.backend_elearing.course.entity.Enrollment;
import vn.elearning.backend_elearing.course.enums.EnrollmentStatus;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface EnrollmentRepository extends JpaRepository<Enrollment, Long> {
    @Query("SELECT COUNT(e) > 0 FROM Enrollment e WHERE e.userId.id = :userId AND e.courseId.id = :courseId")
    boolean existsByUserIdAndCourseId(@Param("userId") Long userId, @Param("courseId") Long courseId);

    @Query("SELECT e FROM Enrollment e WHERE e.userId.id = :userId AND e.courseId.id = :courseId")
    Optional<Enrollment> findByUserIdAndCourseId(@Param("userId") Long userId, @Param("courseId") Long courseId);

    // Lấy danh sách khóa học đã đăng ký của học viên, sắp xếp mới nhất lên đầu
    List<Enrollment> findAllByUserId_IdOrderByCreatedAtDesc(Long userId);

    // Đếm số học viên ghi danh theo từng khóa học: mỗi phần tử là [courseId, count]
    // Các lượt đăng ký theo trạng thái, nạp sẵn khóa và danh mục (dùng cho cá nhân hóa)
    @Query("""
            SELECT e FROM Enrollment e
            JOIN FETCH e.courseId c
            JOIN FETCH c.category
            WHERE e.userId.id = :userId AND e.status = :status
            ORDER BY e.createdAt
            """)
    List<Enrollment> findWithCourseByUser(@Param("userId") Long userId,
                                          @Param("status") EnrollmentStatus status);

    @Query("SELECT e.courseId.id, COUNT(e) FROM Enrollment e WHERE e.courseId.id IN :courseIds GROUP BY e.courseId.id")
    List<Object[]> countGroupByCourseIds(@Param("courseIds") Collection<Long> courseIds);
}
