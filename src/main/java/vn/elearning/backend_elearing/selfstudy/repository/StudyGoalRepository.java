package vn.elearning.backend_elearing.selfstudy.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import vn.elearning.backend_elearing.selfstudy.entity.StudyGoal;

import java.util.Optional;

public interface StudyGoalRepository extends JpaRepository<StudyGoal, Long> {

    Optional<StudyGoal> findByUserId(Long userId);
}
