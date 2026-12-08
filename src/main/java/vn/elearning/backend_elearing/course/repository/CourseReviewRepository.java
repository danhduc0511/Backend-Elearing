package vn.elearning.backend_elearing.course.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import vn.elearning.backend_elearing.course.entity.CourseReview;

import java.util.List;
import java.util.Optional;

@Repository
public interface CourseReviewRepository extends JpaRepository<CourseReview, Long> {

    // Lịch sử duyệt của một khóa, mới nhất trước
    List<CourseReview> findByCourse_IdOrderByCreatedAtDesc(Long courseId);

    // Bước duyệt gần nhất của một khóa
    Optional<CourseReview> findFirstByCourse_IdOrderByCreatedAtDesc(Long courseId);
}
