package vn.elearning.backend_elearing.community.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import vn.elearning.backend_elearing.community.entity.Upvote;

import java.util.Collection;
import java.util.List;

@Repository
public interface UpvoteRepository extends JpaRepository<Upvote, Long> {

    void deleteByUserIdAndPostId(Long userId, Long postId);

    // Mỗi phần tử: [postId, số upvote]
    @Query("SELECT u.post.id, COUNT(u) FROM Upvote u WHERE u.post.id IN :postIds GROUP BY u.post.id")
    List<Object[]> countByPostIds(@Param("postIds") Collection<Long> postIds);

    @Query("SELECT u.post.id FROM Upvote u WHERE u.user.id = :userId AND u.post.id IN :postIds")
    List<Long> findPostIdsUpvotedBy(@Param("userId") Long userId, @Param("postIds") Collection<Long> postIds);
}
