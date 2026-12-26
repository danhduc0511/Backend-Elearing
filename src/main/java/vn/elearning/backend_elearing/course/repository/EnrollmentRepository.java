package vn.elearning.backend_elearing.course.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import vn.elearning.backend_elearing.course.entity.Enrollment;
import vn.elearning.backend_elearing.course.enums.EnrollmentStatus;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface EnrollmentRepository extends JpaRepository<Enrollment, Long> {
    @Query("SELECT COUNT(e) > 0 FROM Enrollment e WHERE e.userId.id = :userId AND e.courseId.id = :courseId")
    boolean existsByUserIdAndCourseId(@Param("userId") Long userId, @Param("courseId") Long courseId);

    // Trong các khóa đã cho, những khóa học viên đã ghi danh
    @Query("SELECT e.courseId.id FROM Enrollment e WHERE e.userId.id = :userId AND e.courseId.id IN :courseIds")
    List<Long> findEnrolledCourseIds(@Param("userId") Long userId, @Param("courseIds") Collection<Long> courseIds);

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

    // Khóa đã đăng ký của học viên theo nhiều trạng thái, nạp sẵn khóa (dùng cho tự học)
    @Query("""
            SELECT e FROM Enrollment e
            JOIN FETCH e.courseId c
            WHERE e.userId.id = :userId AND e.status IN :statuses
            ORDER BY e.createdAt DESC
            """)
    List<Enrollment> findWithCourseByUserAndStatusIn(@Param("userId") Long userId,
                                                     @Param("statuses") Collection<EnrollmentStatus> statuses);

    @Query("SELECT e.courseId.id, COUNT(e) FROM Enrollment e WHERE e.courseId.id IN :courseIds GROUP BY e.courseId.id")
    List<Object[]> countGroupByCourseIds(@Param("courseIds") Collection<Long> courseIds);

    // Đếm số khóa đã đăng ký (bỏ lượt đã hủy) theo từng học viên: mỗi phần tử là [userId, count]
    @Query("""
            SELECT e.userId.id, COUNT(e) FROM Enrollment e
            WHERE e.userId.id IN :userIds AND e.status <> vn.elearning.backend_elearing.course.enums.EnrollmentStatus.CANCELLED
            GROUP BY e.userId.id
            """)
    List<Object[]> countActiveGroupByUserIds(@Param("userIds") Collection<Long> userIds);

    // Id học viên có ghi danh ở trạng thái cho trước của một khóa (người nhận thông báo khóa học)
    @Query("SELECT e.userId.id FROM Enrollment e WHERE e.courseId.id = :courseId AND e.status = :status")
    List<Long> findUserIdsByCourseAndStatus(@Param("courseId") Long courseId,
                                            @Param("status") EnrollmentStatus status);

    // Ghi lần nhắc nếu từ :since chưa nhắc; trả 0 khi đã nhắc (hai yêu cầu cùng lúc chỉ một thành công)
    @Modifying
    @Query("""
            UPDATE Enrollment e SET e.lastRemindedAt = :now
            WHERE e.id = :id AND (e.lastRemindedAt IS NULL OR e.lastRemindedAt < :since)
            """)
    int markReminded(@Param("id") Long id, @Param("now") Instant now, @Param("since") Instant since);
}
