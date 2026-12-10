package vn.elearning.backend_elearing.mistakes.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import vn.elearning.backend_elearing.mistakes.entity.MistakeExplanation;

import java.util.Optional;

@Repository
public interface MistakeExplanationRepository extends JpaRepository<MistakeExplanation, Long> {

    Optional<MistakeExplanation> findByQuestion_IdAndAnswerKey(Long questionId, String answerKey);
}
