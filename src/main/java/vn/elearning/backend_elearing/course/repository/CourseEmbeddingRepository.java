package vn.elearning.backend_elearing.course.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;
import vn.elearning.backend_elearing.course.entity.CourseEmbedding;

import java.util.List;

@Repository
public interface CourseEmbeddingRepository extends JpaRepository<CourseEmbedding, Long> {

    interface HashRow {
        Long getCourseId();

        String getContentHash();
    }

    // Không lấy cột vector: chỉ cần biết khóa nào đã đổi nội dung
    @Query("SELECT e.courseId AS courseId, e.contentHash AS contentHash FROM CourseEmbedding e")
    List<HashRow> findHashes();
}
