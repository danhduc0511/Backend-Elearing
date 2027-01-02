package vn.elearning.backend_elearing.course.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.stereotype.Repository;
import vn.elearning.backend_elearing.course.entity.Course;
import vn.elearning.backend_elearing.course.enums.CourseStaus;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface CourseRepository extends JpaRepository<Course,Long>, JpaSpecificationExecutor<Course> {

    // Tìm khóa theo điều kiện (trợ lý AI), nạp sẵn giảng viên + danh mục để tránh N+1
    @Override
    @EntityGraph(attributePaths = {"teacher", "category"})
    Page<Course> findAll(Specification<Course> spec, Pageable pageable);

    Page<Course> findByCourseStaus(CourseStaus courseStaus, Pageable pageable);
    long countByCourseStaus(CourseStaus courseStaus);
    Optional<Course> findBySlugAndCourseStaus(String slug, CourseStaus courseStaus);

    // Khóa học do giảng viên tạo (mọi trạng thái), nạp sẵn danh mục để tránh N+1
    @EntityGraph(attributePaths = "category")
    Page<Course> findByTeacherId(Long teacherId, Pageable pageable);

    // Danh sách khóa theo trạng thái cho trang duyệt của admin, nạp sẵn giảng viên + danh mục
    @EntityGraph(attributePaths = {"teacher", "category"})
    Page<Course> findWithTeacherByCourseStaus(CourseStaus courseStaus, Pageable pageable);

    // Khóa dòng khóa học khi duyệt/từ chối để hai admin không xử lý trùng
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT c FROM Course c WHERE c.id = :id")
    Optional<Course> findForUpdateById(@Param("id") Long id);

    // Mọi khóa đã xuất bản kèm danh mục, để tính vector cho trợ lý AI
    @Query("""
            SELECT c FROM Course c JOIN FETCH c.category
            WHERE c.courseStaus = vn.elearning.backend_elearing.course.enums.CourseStaus.PUBLISHED
            ORDER BY c.id
            """)
    List<Course> findPublishedWithCategory();

    long countByCategory_Id(Long categoryId);

    // Đếm số khóa học theo từng danh mục: mỗi phần tử là [categoryId, count]
    @Query("SELECT c.category.id, COUNT(c) FROM Course c GROUP BY c.category.id")
    List<Object[]> countGroupByCategory();

    // Đếm số khóa học theo từng giảng viên: mỗi phần tử là [teacherId, count]
    @Query("SELECT c.teacher.id, COUNT(c) FROM Course c WHERE c.teacher.id IN :teacherIds GROUP BY c.teacher.id")
    List<Object[]> countGroupByTeacherIds(@Param("teacherIds") Collection<Long> teacherIds);

    // Tên danh mục đang có khóa đã xuất bản (nút gợi ý của trợ lý AI)
    @Query("""
            SELECT DISTINCT c.category.title FROM Course c
            WHERE c.courseStaus = vn.elearning.backend_elearing.course.enums.CourseStaus.PUBLISHED
            ORDER BY c.category.title
            """)
    List<String> findPublishedCategoryTitles();

    // Khóa AI chọn còn đề xuất được: đã xuất bản, học viên chưa đăng ký (trừ lượt đã hủy)
    @Query("""
            SELECT c FROM Course c JOIN FETCH c.teacher JOIN FETCH c.category
            WHERE c.id IN :ids
              AND c.courseStaus = vn.elearning.backend_elearing.course.enums.CourseStaus.PUBLISHED
              AND c.id NOT IN (
                  SELECT e.courseId.id FROM Enrollment e
                  WHERE e.userId.id = :userId
                    AND e.status <> vn.elearning.backend_elearing.course.enums.EnrollmentStatus.CANCELLED)
            """)
    List<Course> findRecommendable(@Param("ids") Collection<Long> ids, @Param("userId") Long userId);
}
