package vn.elearning.backend_elearing.course.repository;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import vn.elearning.backend_elearing.course.entity.Course;
import vn.elearning.backend_elearing.course.entity.Lesson;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface LessonRepository extends JpaRepository<Lesson, Long> {

    // Mọi bài của các khóa, xếp theo khóa → thứ tự chương → thứ tự bài (dùng cho lộ trình)
    @Query("""
            SELECT l FROM Lesson l
            JOIN FETCH l.chapter ch
            WHERE ch.course.id IN :courseIds
            ORDER BY ch.course.id, ch.orderIndex, ch.id, l.orderIndex, l.id
            """)
    List<Lesson> findOrderedByCourseIds(@Param("courseIds") Collection<Long> courseIds);
    long countByChapterId(Long chapterId);
    List<Lesson> findByChapterId(Long chapterId);

    // Bài học của nhiều chương trong một query, sắp theo thứ tự trong chương
    List<Lesson> findByChapter_IdInOrderByOrderIndexAsc(Collection<Long> chapterIds);

    long countByChapter_Course_Id(Long courseId);

    // Đếm số bài học theo từng khóa học: mỗi phần tử là [courseId, count]
    @Query("SELECT l.chapter.course.id, COUNT(l) FROM Lesson l WHERE l.chapter.course.id IN :courseIds GROUP BY l.chapter.course.id")
    List<Object[]> countGroupByCourseIds(@Param("courseIds") Collection<Long> courseIds);

    // Lấy bài học kèm chương và khóa học trong một query (dùng để kiểm tra giảng viên chủ khóa)
    @EntityGraph(attributePaths = {"chapter", "chapter.course"})
    @Query("SELECT l FROM Lesson l WHERE l.id = :id")
    Optional<Lesson> findWithCourseById(@Param("id") Long id);
}
