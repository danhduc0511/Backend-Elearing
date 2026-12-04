package vn.elearning.backend_elearing.personalization.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import vn.elearning.backend_elearing.personalization.entity.LearningAdvice;

import java.util.Optional;

@Repository
public interface LearningAdviceRepository extends JpaRepository<LearningAdvice, Long> {

    // Lời khuyên mới nhất của user cho một khóa
    Optional<LearningAdvice> findFirstByUser_IdAndCourse_IdOrderByCreatedAtDesc(Long userId, Long courseId);

    // Lời khuyên chung mới nhất (không gắn khóa)
    Optional<LearningAdvice> findFirstByUser_IdAndCourseIsNullOrderByCreatedAtDesc(Long userId);
}
