package vn.elearning.backend_elearing.course.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import vn.elearning.backend_elearing.course.entity.LessonProgress;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface LessonProgressRepository extends JpaRepository<LessonProgress, Long> {
    Optional<LessonProgress> findByUserIdAndLessonId(Long userId, Long lessonId);

    @Query("""
                SELECT COUNT(lp) 
                FROM LessonProgress lp 
                WHERE lp.lesson.chapter.course.id = :courseId
                     AND lp.isCompleted = true
                     AND lp.user.id = :userId
            """)
    long countCompletedLessons(@Param("userId") Long userId, @Param("courseId") Long courseId);

    // Mã các bài đã hoàn thành trong khóa (trang học đánh dấu bài đã xong)
    @Query("""
                SELECT lp.lesson.id
                FROM LessonProgress lp
                WHERE lp.lesson.chapter.course.id = :courseId
                     AND lp.isCompleted = true
                     AND lp.user.id = :userId
            """)
    List<Long> findCompletedLessonIds(@Param("userId") Long userId, @Param("courseId") Long courseId);

    // Số bài hoàn thành từ một mốc thời gian (mục tiêu tuần)
    long countByUser_IdAndIsCompletedTrueAndUpdatedAtGreaterThanEqual(Long userId, Instant since);

    // Thời điểm hoàn thành mọi bài đã xong của học viên (chuỗi ngày học)
    @Query("SELECT lp.completedAt FROM LessonProgress lp WHERE lp.user.id = :userId AND lp.isCompleted = true AND lp.completedAt IS NOT NULL")
    List<Instant> findCompletedAtByUser(@Param("userId") Long userId);

    // Tiến độ của học viên trong các khóa, nạp sẵn bài học và chương
    @Query("""
                SELECT lp FROM LessonProgress lp
                JOIN FETCH lp.lesson l
                JOIN FETCH l.chapter ch
                WHERE lp.user.id = :userId AND ch.course.id IN :courseIds
            """)
    List<LessonProgress> findByUserInCourses(@Param("userId") Long userId,
                                             @Param("courseIds") Collection<Long> courseIds);
}
