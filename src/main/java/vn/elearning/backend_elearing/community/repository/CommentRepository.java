package vn.elearning.backend_elearing.community.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;
import vn.elearning.backend_elearing.community.entity.Comment;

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
}
