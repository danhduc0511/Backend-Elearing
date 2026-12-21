package vn.elearning.backend_elearing.course.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import vn.elearning.backend_elearing.course.entity.CourseRating;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface CourseRatingRepository extends JpaRepository<CourseRating, Long> {

    // Điểm của một khóa: chỉ tính đánh giá đang hiện
    interface CourseRatingStats {
        Long getCourseId();

        Double getAverage();

        Long getCount();
    }

    // Số lượt theo từng mức sao
    interface StarCount {
        Integer getStars();

        Long getCount();
    }

    @Query("""
            SELECT r FROM CourseRating r JOIN FETCH r.user
            WHERE r.course.id = :courseId AND r.user.id = :userId
            """)
    Optional<CourseRating> findByCourseAndUser(@Param("courseId") Long courseId, @Param("userId") Long userId);

    boolean existsByCourse_IdAndUser_Id(Long courseId, Long userId);

    // Đánh giá đang hiện của khóa; stars null = mọi mức, unreplied = chỉ chưa có trả lời
    @Query(value = """
            SELECT r FROM CourseRating r JOIN FETCH r.user
            WHERE r.course.id = :courseId AND r.hidden = false
              AND (:stars IS NULL OR r.stars = :stars)
              AND (:unreplied = false OR r.reply IS NULL)
            """,
            countQuery = """
            SELECT COUNT(r) FROM CourseRating r
            WHERE r.course.id = :courseId AND r.hidden = false
              AND (:stars IS NULL OR r.stars = :stars)
              AND (:unreplied = false OR r.reply IS NULL)
            """)
    Page<CourseRating> findVisible(@Param("courseId") Long courseId,
                                   @Param("stars") Integer stars,
                                   @Param("unreplied") boolean unreplied,
                                   Pageable pageable);

    @Query("""
            SELECT r.stars AS stars, COUNT(r) AS count FROM CourseRating r
            WHERE r.course.id = :courseId AND r.hidden = false
            GROUP BY r.stars
            """)
    List<StarCount> countByStars(@Param("courseId") Long courseId);

    long countByCourse_IdAndHiddenFalseAndReplyIsNull(Long courseId);

    // Điểm của nhiều khóa trong 1 truy vấn (danh sách khóa học)
    @Query("""
            SELECT r.course.id AS courseId, AVG(r.stars) AS average, COUNT(r) AS count
            FROM CourseRating r
            WHERE r.course.id IN :courseIds AND r.hidden = false
            GROUP BY r.course.id
            """)
    List<CourseRatingStats> findStats(@Param("courseIds") Collection<Long> courseIds);

    // Admin: mọi đánh giá, lọc trạng thái ẩn và khóa (null = không lọc)
    @Query(value = """
            SELECT r FROM CourseRating r JOIN FETCH r.user JOIN FETCH r.course
            WHERE (:hidden IS NULL OR r.hidden = :hidden)
              AND (:courseId IS NULL OR r.course.id = :courseId)
            """,
            countQuery = """
            SELECT COUNT(r) FROM CourseRating r
            WHERE (:hidden IS NULL OR r.hidden = :hidden)
              AND (:courseId IS NULL OR r.course.id = :courseId)
            """)
    Page<CourseRating> findForAdmin(@Param("hidden") Boolean hidden,
                                    @Param("courseId") Long courseId,
                                    Pageable pageable);

    @Query("SELECT r FROM CourseRating r JOIN FETCH r.user JOIN FETCH r.course WHERE r.id = :id")
    Optional<CourseRating> findWithUserAndCourse(@Param("id") Long id);
}
