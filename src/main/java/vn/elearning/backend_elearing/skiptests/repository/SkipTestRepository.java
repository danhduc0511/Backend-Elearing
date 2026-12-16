package vn.elearning.backend_elearing.skiptests.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import vn.elearning.backend_elearing.skiptests.entity.SkipTest;
import vn.elearning.backend_elearing.skiptests.enums.SkipTestStatus;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface SkipTestRepository extends JpaRepository<SkipTest, Long> {

    // Lượt của chính học viên, kèm bài và chương; của người khác coi như không tồn tại
    @Query("""
            SELECT s FROM SkipTest s
            JOIN FETCH s.lesson l
            JOIN FETCH l.chapter c
            WHERE s.id = :id AND s.user.id = :userId
            """)
    Optional<SkipTest> findOwned(@Param("id") Long id, @Param("userId") Long userId);

    // Lượt gần nhất của một bài theo trạng thái (đang làm dở: tối đa một)
    Optional<SkipTest> findFirstByUser_IdAndLesson_IdAndStatusOrderByStartedAtDesc(
            Long userId, Long lessonId, SkipTestStatus status);

    boolean existsByUser_IdAndLesson_IdAndStatus(Long userId, Long lessonId, SkipTestStatus status);

    // Lần trượt gần nhất của từng bài (tính thời gian chờ), một query cho cả lộ trình
    @Query("""
            SELECT s.lesson.id AS lessonId, MAX(s.submittedAt) AS submittedAt FROM SkipTest s
            WHERE s.user.id = :userId AND s.status = :status AND s.lesson.id IN :lessonIds
            GROUP BY s.lesson.id
            """)
    List<LastSubmitted> findLastSubmittedByLessons(@Param("userId") Long userId,
                                                   @Param("lessonIds") Collection<Long> lessonIds,
                                                   @Param("status") SkipTestStatus status);

    interface LastSubmitted {
        Long getLessonId();

        java.time.Instant getSubmittedAt();
    }

    // Bài đã chứng minh trong một nhóm bài (một query cho cả lộ trình)
    @Query("""
            SELECT DISTINCT s.lesson.id FROM SkipTest s
            WHERE s.user.id = :userId AND s.status = :status AND s.lesson.id IN :lessonIds
            """)
    List<Long> findLessonIdsByStatus(@Param("userId") Long userId,
                                     @Param("lessonIds") Collection<Long> lessonIds,
                                     @Param("status") SkipTestStatus status);

    // Lượt theo trạng thái trong một khóa, cũ nhất trước (dòng thời gian hành trình)
    @Query("""
            SELECT s FROM SkipTest s
            WHERE s.user.id = :userId AND s.status = :status AND s.lesson.chapter.course.id = :courseId
            ORDER BY s.submittedAt ASC
            """)
    List<SkipTest> findInCourseByStatus(@Param("userId") Long userId,
                                        @Param("courseId") Long courseId,
                                        @Param("status") SkipTestStatus status);
}
