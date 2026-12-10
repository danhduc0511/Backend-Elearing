package vn.elearning.backend_elearing.course.repository;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import vn.elearning.backend_elearing.course.entity.CourseReview;
import vn.elearning.backend_elearing.course.enums.ReviewAction;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface CourseReviewRepository extends JpaRepository<CourseReview, Long> {

    // Lịch sử duyệt của một khóa, mới nhất trước
    @EntityGraph(attributePaths = "actor")
    List<CourseReview> findByCourse_IdOrderByCreatedAtDescIdDesc(Long courseId);

    // Bước duyệt gần nhất của một khóa
    Optional<CourseReview> findFirstByCourse_IdOrderByCreatedAtDescIdDesc(Long courseId);

    // Thời điểm gần nhất của một hành động theo từng khóa: mỗi phần tử là [courseId, Instant]
    @Query("""
            SELECT r.course.id, MAX(r.createdAt) FROM CourseReview r
            WHERE r.course.id IN :courseIds AND r.action = :action
            GROUP BY r.course.id
            """)
    List<Object[]> findLatestAtGroupByCourseIds(@Param("courseIds") Collection<Long> courseIds,
                                                @Param("action") ReviewAction action);
}
