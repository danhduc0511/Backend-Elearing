package vn.elearning.backend_elearing.exercises.repository;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import vn.elearning.backend_elearing.course.enums.EnrollmentStatus;
import vn.elearning.backend_elearing.exercises.entity.Exercise;
import vn.elearning.backend_elearing.exercises.enums.Difficulty;
import vn.elearning.backend_elearing.exercises.enums.ExerciseStatus;
import vn.elearning.backend_elearing.exercises.enums.ExerciseType;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface ExerciseRepository extends JpaRepository<Exercise, Long> {

    // Bài tập theo trạng thái trong các khóa, nạp sẵn bài học (dùng cho cá nhân hóa)
    @Query("""
            SELECT e FROM Exercise e
            JOIN FETCH e.lesson l
            WHERE l.chapter.course.id IN :courseIds AND e.status = :status
            """)
    List<Exercise> findWithLessonByCourseIds(@Param("courseIds") Collection<Long> courseIds,
                                             @Param("status") ExerciseStatus status);

    // Bài tập theo trạng thái của một bài học (tài nguyên một bài trên lộ trình)
    List<Exercise> findByLesson_IdAndStatusOrderByIdAsc(Long lessonId, ExerciseStatus status);

    // Lọc đề trong các khóa của giảng viên teacherId theo các tham số tùy chọn.
    // Fetch join bài học → chương → khóa học trong cùng query (chỉ quan hệ ManyToOne nên phân trang vẫn chạy ở DB);
    // countQuery riêng để câu đếm không phải fetch.
    @Query(value = """
            SELECT e FROM Exercise e
            JOIN FETCH e.lesson l
            JOIN FETCH l.chapter ch
            JOIN FETCH ch.course c
            WHERE c.teacher.id = :teacherId
              AND (:courseId IS NULL OR c.id = :courseId)
              AND (:lessonId IS NULL OR l.id = :lessonId)
              AND (:status IS NULL OR e.status = :status)
              AND (:exerciseType IS NULL OR e.exerciseType = :exerciseType)
              AND (:difficulty IS NULL OR e.difficulty = :difficulty)
            """,
            countQuery = """
                    SELECT COUNT(e) FROM Exercise e
                    JOIN e.lesson l
                    JOIN l.chapter ch
                    JOIN ch.course c
                    WHERE c.teacher.id = :teacherId
                      AND (:courseId IS NULL OR c.id = :courseId)
                      AND (:lessonId IS NULL OR l.id = :lessonId)
                      AND (:status IS NULL OR e.status = :status)
                      AND (:exerciseType IS NULL OR e.exerciseType = :exerciseType)
                      AND (:difficulty IS NULL OR e.difficulty = :difficulty)
                    """)
    Page<Exercise> search(@Param("teacherId") Long teacherId,
                          @Param("courseId") Long courseId,
                          @Param("lessonId") Long lessonId,
                          @Param("status") ExerciseStatus status,
                          @Param("exerciseType") ExerciseType exerciseType,
                          @Param("difficulty") Difficulty difficulty,
                          Pageable pageable);

    // Lọc đề đã xuất bản trong các khóa học viên đã ghi danh (ACTIVE hoặc COMPLETED) theo các tham số tùy chọn.
    @Query(value = """
            SELECT e FROM Exercise e
            JOIN FETCH e.lesson l
            JOIN FETCH l.chapter ch
            JOIN FETCH ch.course c
            WHERE e.status = vn.elearning.backend_elearing.exercises.enums.ExerciseStatus.PUBLISHED
              AND EXISTS (
                    SELECT en.id FROM Enrollment en
                    WHERE en.userId.id = :studentId
                      AND en.courseId.id = c.id
                      AND en.status IN :enrollmentStatuses
              )
              AND (:courseId IS NULL OR c.id = :courseId)
              AND (:lessonId IS NULL OR l.id = :lessonId)
              AND (:exerciseType IS NULL OR e.exerciseType = :exerciseType)
              AND (:difficulty IS NULL OR e.difficulty = :difficulty)
            """,
            countQuery = """
                    SELECT COUNT(e) FROM Exercise e
                    JOIN e.lesson l
                    JOIN l.chapter ch
                    JOIN ch.course c
                    WHERE e.status = vn.elearning.backend_elearing.exercises.enums.ExerciseStatus.PUBLISHED
                      AND EXISTS (
                            SELECT en.id FROM Enrollment en
                            WHERE en.userId.id = :studentId
                              AND en.courseId.id = c.id
                              AND en.status IN :enrollmentStatuses
                      )
                      AND (:courseId IS NULL OR c.id = :courseId)
                      AND (:lessonId IS NULL OR l.id = :lessonId)
                      AND (:exerciseType IS NULL OR e.exerciseType = :exerciseType)
                      AND (:difficulty IS NULL OR e.difficulty = :difficulty)
                    """)
    Page<Exercise> searchForStudent(@Param("studentId") Long studentId,
                                    @Param("enrollmentStatuses") Collection<EnrollmentStatus> enrollmentStatuses,
                                    @Param("courseId") Long courseId,
                                    @Param("lessonId") Long lessonId,
                                    @Param("exerciseType") ExerciseType exerciseType,
                                    @Param("difficulty") Difficulty difficulty,
                                    Pageable pageable);

    // Đếm số câu của nhiều đề trong một query, tránh nạp toàn bộ câu hỏi chỉ để lấy size()
    @Query("""
            SELECT eq.exercise.id AS exerciseId, COUNT(eq) AS questionCount
            FROM ExerciseQuestion eq
            WHERE eq.exercise.id IN :exerciseIds
            GROUP BY eq.exercise.id
            """)
    List<QuestionCount> countQuestionsByExerciseIds(@Param("exerciseIds") Collection<Long> exerciseIds);

    // Lấy đề nếu thuộc khóa của giảng viên; bảng lesson/chapter/course chỉ dùng để lọc, chỉ nạp cột của exercises
    Optional<Exercise> findByIdAndLesson_Chapter_Course_Teacher_Id(Long id, Long teacherId);

    // Như trên nhưng khóa dòng đề (SELECT ... FOR UPDATE) để hai lần nối câu đồng thời không trùng thứ tự
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT e FROM Exercise e WHERE e.id = :id AND e.lesson.chapter.course.teacher.id = :teacherId")
    Optional<Exercise> findForUpdate(@Param("id") Long id, @Param("teacherId") Long teacherId);

    // Lấy đề kèm bài học và chương (ManyToOne) để biết khóa học khi kiểm tra enrollment
    @Query("""
            SELECT e FROM Exercise e
            JOIN FETCH e.lesson l
            JOIN FETCH l.chapter
            WHERE e.id = :id
            """)
    Optional<Exercise> findWithChapterById(@Param("id") Long id);

    // Số đề của một khóa theo trạng thái; trạng thái không có đề thì không có dòng
    @Query("""
            SELECT e.status AS status, COUNT(e) AS exerciseCount
            FROM Exercise e
            WHERE e.lesson.chapter.course.id = :courseId
            GROUP BY e.status
            """)
    List<StatusCount> countByStatusOfCourse(@Param("courseId") Long courseId);

    interface StatusCount {
        ExerciseStatus getStatus();

        Long getExerciseCount();
    }

    interface QuestionCount {
        Long getExerciseId();

        Long getQuestionCount();
    }
}
