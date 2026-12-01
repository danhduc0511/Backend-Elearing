package vn.elearning.backend_elearing.course.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import vn.elearning.backend_elearing.course.entity.Chapter;

import java.util.Collection;
import java.util.List;

@Repository
public interface ChapterRepository extends JpaRepository<Chapter, Long> {
    long countByCourseId(Long courseId);

    List<Chapter> findByCourse_IdOrderByOrderIndexAsc(Long courseId);

    // Đếm số chương theo từng khóa học: mỗi phần tử là [courseId, count]
    @Query("SELECT c.course.id, COUNT(c) FROM Chapter c WHERE c.course.id IN :courseIds GROUP BY c.course.id")
    List<Object[]> countGroupByCourseIds(@Param("courseIds") Collection<Long> courseIds);
}
