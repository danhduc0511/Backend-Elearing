package vn.elearning.backend_elearing.community.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import vn.elearning.backend_elearing.community.entity.Upvote;

@Repository
public interface UpvoteRepository extends JpaRepository<Upvote, Long> {

    void deleteByUserIdAndPostId(Long userId, Long postId);
}
