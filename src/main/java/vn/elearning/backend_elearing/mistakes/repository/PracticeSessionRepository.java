package vn.elearning.backend_elearing.mistakes.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import vn.elearning.backend_elearing.mistakes.entity.PracticeSession;
import vn.elearning.backend_elearing.mistakes.enums.PracticeStatus;

import java.util.List;
import java.util.Optional;

@Repository
public interface PracticeSessionRepository extends JpaRepository<PracticeSession, Long> {

    // Lượt của chính học viên; của người khác coi như không tồn tại
    @Query("SELECT p FROM PracticeSession p JOIN FETCH p.course WHERE p.id = :id AND p.user.id = :userId")
    Optional<PracticeSession> findOwned(@Param("id") Long id, @Param("userId") Long userId);

    // Lượt đang làm dở của một khóa (tối đa một)
    Optional<PracticeSession> findFirstByUser_IdAndCourse_IdAndStatusOrderByStartedAtDesc(
            Long userId, Long courseId, PracticeStatus status);

    // Các lượt đã nộp, kèm khóa, để gom lỗi sai
    @Query("""
            SELECT p FROM PracticeSession p
            JOIN FETCH p.course
            WHERE p.user.id = :userId AND p.status = :status
            """)
    List<PracticeSession> findWithCourseByUser(@Param("userId") Long userId,
                                               @Param("status") PracticeStatus status);
}
