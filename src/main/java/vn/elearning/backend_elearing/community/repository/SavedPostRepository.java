package vn.elearning.backend_elearing.community.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import vn.elearning.backend_elearing.community.entity.SavedPost;

import java.util.Collection;
import java.util.List;

@Repository
public interface SavedPostRepository extends JpaRepository<SavedPost, Long> {
    boolean existsByUserIdAndPostId(Long userId, Long postId);

    void deleteByUserIdAndPostId(Long userId, Long postId);

    @Query("SELECT s.post.id FROM SavedPost s WHERE s.user.id = :userId AND s.post.id IN :postIds")
    List<Long> findPostIdsSavedBy(@Param("userId") Long userId, @Param("postIds") Collection<Long> postIds);

    // Bài lưu gần nhất trước
    @Query("SELECT s.post.id FROM SavedPost s WHERE s.user.id = :userId ORDER BY s.createdAt DESC, s.id DESC")
    Page<Long> findSavedPostIds(@Param("userId") Long userId, Pageable pageable);
}
