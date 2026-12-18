package vn.elearning.backend_elearing.personalization.repository;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import vn.elearning.backend_elearing.personalization.entity.LearningProfile;

import java.util.Optional;

@Repository
public interface LearningProfileRepository extends JpaRepository<LearningProfile, Long> {

    // Hồ sơ của user, nạp luôn các khóa tập trung
    @EntityGraph(attributePaths = "focusCourses")
    Optional<LearningProfile> findByUser_Id(Long userId);
}
