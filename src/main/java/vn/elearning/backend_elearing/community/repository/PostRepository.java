package vn.elearning.backend_elearing.community.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import vn.elearning.backend_elearing.community.entity.Post;

import java.util.List;

@Repository
public interface PostRepository extends JpaRepository<Post, Long> {
    Page<Post> findAllByCourses_Course_Id(Long courseId, Pageable pageable);

    List<Post> findAllByUserIdOrderByCreatedAtDesc(Long userId);

    @Query("""
            SELECT distinct p.id FROM Post p
                        JOIN p.courses pc
                                     WHERE pc.course.id = :courseId
            """)
    List<Long> findPostIdByCourseId(@Param("courseId") Long courseId);

    @Query("SELECT distinct p.id FROM Post p WHERE p.user.id = :userId")
    List<Long> findPostIdByUserId(@Param("userId") Long userId);


    @Query("SELECT p FROM Post p LEFT JOIN FETCH p.courses WHERE p.id IN :ids")
    List<Post> findAllWithCoursesByIdIn(@Param("ids") List<Long> ids);

    @EntityGraph(attributePaths = {"user", "postHashtags.hashtag", "courses.course"})
    @Query("SELECT p FROM Post p WHERE p.id IN :ids ")
    Page<Post> findAllWithAssociationsByIdIn(@Param("ids") List<Long> ids, Pageable pageable);
}
