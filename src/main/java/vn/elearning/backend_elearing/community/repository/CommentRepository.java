package vn.elearning.backend_elearing.community.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import vn.elearning.backend_elearing.community.entity.Comment;

import java.util.Collection;
import java.util.List;

@Repository
public interface CommentRepository extends JpaRepository<Comment, Long> {
    @Query("""
            select c
            from Comment c
            join fetch c.user
            where c.parent.id = :id
            """)
    List<Comment> findAllByParent_Id(Long id);

    @Query("""
            select c
            from Comment c
            join fetch c.user
            where c.post.id = :id
            """)
    List<Comment> findAllByPost_Id(Long id);

    @Query("""
            select c
            from Comment c
            join fetch c.user
            where c.lesson.id = :id
            """)
    List<Comment> findAllByLesson_Id(Long id);

    // Mỗi phần tử: [postId, số bình luận]
    @Query("SELECT c.post.id, COUNT(c) FROM Comment c WHERE c.post.id IN :postIds GROUP BY c.post.id")
    List<Object[]> countByPostIds(@Param("postIds") Collection<Long> postIds);
}
