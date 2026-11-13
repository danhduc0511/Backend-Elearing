package vn.elearning.backend_elearing.course.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import vn.elearning.backend_elearing.course.entity.LessonProgress;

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
}
