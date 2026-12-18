package vn.elearning.backend_elearing.exercises.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import vn.elearning.backend_elearing.exercises.entity.ExerciseSubmission;
import vn.elearning.backend_elearing.exercises.enums.GradingStatus;
import vn.elearning.backend_elearing.exercises.enums.SubmissionStatus;

import java.util.List;
import java.util.Optional;
import java.util.Set;

@Repository
public interface ExerciseSubmissionRepository extends JpaRepository<ExerciseSubmission, Long> {

    // Lượt theo trạng thái của (học viên, đề); với IN_PROGRESS có unique index nên tối đa một dòng
    Optional<ExerciseSubmission> findByUser_IdAndExercise_IdAndStatus(
            Long userId, Long exerciseId, SubmissionStatus status);

    // Lượt theo id, chỉ khi thuộc học viên đang gọi
    Optional<ExerciseSubmission> findByIdAndUser_Id(Long id, Long userId);

    // Mọi lượt của học viên, mọi trạng thái
    Page<ExerciseSubmission> findByUser_Id(Long userId, Pageable pageable);

    // Mọi lượt của học viên trong một đề
    Page<ExerciseSubmission> findByUser_IdAndExercise_Id(Long userId, Long exerciseId, Pageable pageable);

    // Mọi lượt của học viên trong một khóa (đề → bài học → chương → khóa)
    Page<ExerciseSubmission> findByUser_IdAndExercise_Lesson_Chapter_Course_Id(
            Long userId, Long courseId, Pageable pageable);

    // Các khóa học viên đã làm bài, khóa có lượt gần nhất đứng trước
    @Query("""
            SELECT c.id AS courseId, c.title AS courseTitle, COUNT(s) AS submissionCount
            FROM ExerciseSubmission s
            JOIN s.exercise.lesson.chapter.course c
            WHERE s.user.id = :userId
            GROUP BY c.id, c.title
            ORDER BY MAX(s.startedAt) DESC
            """)
    List<CourseSubmissionCount> countByCourse(@Param("userId") Long userId);

    interface CourseSubmissionCount {
        Long getCourseId();

        String getCourseTitle();

        Long getSubmissionCount();
    }

    // Thống kê bằng một query tổng hợp; correctCount khác null là lượt trắc nghiệm
    @Query("""
            SELECT COUNT(s) AS totalSubmissions,
                   COALESCE(SUM(CASE WHEN s.correctCount IS NOT NULL THEN s.totalQuestions ELSE 0 END), 0)
                       AS totalQuestions,
                   COALESCE(SUM(s.correctCount), 0) AS totalCorrect,
                   AVG(s.score * 10 / NULLIF(s.maxScore, 0)) AS avgScore,
                   COALESCE(SUM(CASE WHEN s.score = s.maxScore THEN 1 ELSE 0 END), 0) AS perfectScores
            FROM ExerciseSubmission s
            WHERE s.user.id = :userId AND s.status = :status AND s.gradingStatus = :gradingStatus
            """)
    SubmissionStatistics getStatistics(@Param("userId") Long userId,
                                       @Param("status") SubmissionStatus status,
                                       @Param("gradingStatus") GradingStatus gradingStatus);

    // Id các đề học viên đã có lượt ở trạng thái này
    @Query("SELECT DISTINCT s.exercise.id FROM ExerciseSubmission s WHERE s.user.id = :userId AND s.status = :status")
    Set<Long> findExerciseIdsByUserAndStatus(@Param("userId") Long userId,
                                             @Param("status") SubmissionStatus status);

    // Lượt theo trạng thái của học viên, nạp sẵn đề → bài học → chương → khóa (dùng cho cá nhân hóa)
    @Query("""
            SELECT s FROM ExerciseSubmission s
            JOIN FETCH s.exercise e
            JOIN FETCH e.lesson l
            JOIN FETCH l.chapter ch
            JOIN FETCH ch.course
            WHERE s.user.id = :userId AND s.status = :status AND s.gradingStatus = :gradingStatus
            """)
    List<ExerciseSubmission> findWithLessonByUser(@Param("userId") Long userId,
                                                  @Param("status") SubmissionStatus status,
                                                  @Param("gradingStatus") GradingStatus gradingStatus);

    // Lượt đã nộp của học viên trong một khóa, chỉ lấy cột cần cho lộ trình (một query cho cả khóa)
    @Query("""
            SELECT s.exercise.id AS exerciseId, s.exercise.lesson.id AS lessonId,
                   s.gradingStatus AS gradingStatus, s.score AS score, s.maxScore AS maxScore,
                   s.submittedAt AS submittedAt
            FROM ExerciseSubmission s
            WHERE s.user.id = :userId AND s.status = :status
              AND s.exercise.lesson.chapter.course.id = :courseId
            """)
    List<AttemptRow> findAttemptsInCourse(@Param("userId") Long userId,
                                          @Param("courseId") Long courseId,
                                          @Param("status") SubmissionStatus status);

    interface AttemptRow {
        Long getExerciseId();

        Long getLessonId();

        GradingStatus getGradingStatus();

        java.math.BigDecimal getScore();

        java.math.BigDecimal getMaxScore();

        java.time.Instant getSubmittedAt();
    }
}
