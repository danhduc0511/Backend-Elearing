package vn.elearning.backend_elearing.course.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import vn.elearning.backend_elearing.course.entity.CourseAnnouncement;

@Repository
public interface CourseAnnouncementRepository extends JpaRepository<CourseAnnouncement, Long> {

    // Thông báo giảng viên đã gửi, nạp sẵn khóa; courseId null = mọi khóa
    @Query(value = """
            SELECT a FROM CourseAnnouncement a JOIN FETCH a.course c
            WHERE a.teacherId = :teacherId AND (:courseId IS NULL OR c.id = :courseId)
            """,
            countQuery = """
            SELECT COUNT(a) FROM CourseAnnouncement a
            WHERE a.teacherId = :teacherId AND (:courseId IS NULL OR a.course.id = :courseId)
            """)
    Page<CourseAnnouncement> findSent(@Param("teacherId") Long teacherId,
                                      @Param("courseId") Long courseId,
                                      Pageable pageable);
}
