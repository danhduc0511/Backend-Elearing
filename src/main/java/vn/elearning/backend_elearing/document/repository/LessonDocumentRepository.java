package vn.elearning.backend_elearing.document.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import vn.elearning.backend_elearing.document.entity.LessonDocument;

import java.util.List;
import java.util.Optional;

@Repository
public interface LessonDocumentRepository
        extends JpaRepository<LessonDocument, Long>, JpaSpecificationExecutor<LessonDocument> {

    // Nạp bài học -> chương -> khóa học cùng câu truy vấn để tránh N+1
    @Override
    @EntityGraph(attributePaths = {"lesson", "lesson.chapter", "lesson.chapter.course"})
    Page<LessonDocument> findAll(Specification<LessonDocument> spec, Pageable pageable);

    @EntityGraph(attributePaths = {"lesson", "lesson.chapter", "lesson.chapter.course"})
    Optional<LessonDocument> findWithCourseById(Long id);

    @EntityGraph(attributePaths = {"lesson", "lesson.chapter", "lesson.chapter.course"})
    List<LessonDocument> findByLesson_IdOrderByCreatedAtAscIdAsc(Long lessonId);

    // Thống kê theo loại file: mỗi phần tử là [fileType, count, sum(downloadCount)]
    @Query("""
            SELECT d.fileType, COUNT(d), COALESCE(SUM(d.downloadCount), 0)
            FROM LessonDocument d
            WHERE d.lesson.chapter.course.teacher.id = :teacherId
            GROUP BY d.fileType
            """)
    List<Object[]> countByFileTypeForTeacher(@Param("teacherId") Long teacherId);

    @Modifying
    @Query("UPDATE LessonDocument d SET d.downloadCount = d.downloadCount + 1 WHERE d.id = :id")
    void incrementDownloadCount(@Param("id") Long id);
}
