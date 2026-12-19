package vn.elearning.backend_elearing.exercises.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import vn.elearning.backend_elearing.exercises.entity.Question;
import vn.elearning.backend_elearing.exercises.enums.Difficulty;
import vn.elearning.backend_elearing.exercises.enums.ExerciseStatus;
import vn.elearning.backend_elearing.exercises.enums.QuestionType;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface QuestionRepository extends JpaRepository<Question, Long> {

    // Lọc câu ngân hàng chưa xóa trong các khóa của giảng viên teacherId.
    // keywordPattern luôn khác null: service truyền "%từ khóa%" đã viết thường, escape %, _ và ! bằng '!', hoặc "%" để không lọc.
    // unassigned = true chỉ lấy câu chưa gắn bài (khi đó service bỏ chapterId, lessonId).
    // Fetch join khóa, bài, chương (đều ManyToOne) nên phân trang vẫn chạy ở DB; lựa chọn nạp theo lô nhờ @BatchSize.
    @Query(value = """
            SELECT q FROM Question q
            JOIN FETCH q.course c
            LEFT JOIN FETCH q.lesson l
            LEFT JOIN FETCH l.chapter ch
            WHERE c.teacher.id = :teacherId
              AND q.deletedAt IS NULL
              AND (:courseId IS NULL OR c.id = :courseId)
              AND (:chapterId IS NULL OR ch.id = :chapterId)
              AND (:lessonId IS NULL OR l.id = :lessonId)
              AND (:unassigned = false OR q.lesson IS NULL)
              AND (:questionType IS NULL OR q.questionType = :questionType)
              AND (:difficulty IS NULL OR q.difficulty = :difficulty)
              AND (:tag IS NULL OR q.tag = :tag)
              AND LOWER(q.content) LIKE :keywordPattern ESCAPE '!'
            """,
            countQuery = """
                    SELECT COUNT(q) FROM Question q
                    JOIN q.course c
                    LEFT JOIN q.lesson l
                    LEFT JOIN l.chapter ch
                    WHERE c.teacher.id = :teacherId
                      AND q.deletedAt IS NULL
                      AND (:courseId IS NULL OR c.id = :courseId)
                      AND (:chapterId IS NULL OR ch.id = :chapterId)
                      AND (:lessonId IS NULL OR l.id = :lessonId)
                      AND (:unassigned = false OR q.lesson IS NULL)
                      AND (:questionType IS NULL OR q.questionType = :questionType)
                      AND (:difficulty IS NULL OR q.difficulty = :difficulty)
                      AND (:tag IS NULL OR q.tag = :tag)
                      AND LOWER(q.content) LIKE :keywordPattern ESCAPE '!'
                    """)
    Page<Question> search(@Param("teacherId") Long teacherId,
                          @Param("courseId") Long courseId,
                          @Param("chapterId") Long chapterId,
                          @Param("lessonId") Long lessonId,
                          @Param("unassigned") boolean unassigned,
                          @Param("questionType") QuestionType questionType,
                          @Param("difficulty") Difficulty difficulty,
                          @Param("tag") String tag,
                          @Param("keywordPattern") String keywordPattern,
                          Pageable pageable);

    // Số câu chưa xóa của một khóa theo từng bài; dòng lessonId null là câu chưa gắn bài
    @Query("""
            SELECT l.id AS lessonId, COUNT(q) AS questionCount
            FROM Question q
            LEFT JOIN q.lesson l
            WHERE q.course.id = :courseId AND q.deletedAt IS NULL
            GROUP BY l.id
            """)
    List<LessonQuestionCount> countByLessonOfCourse(@Param("courseId") Long courseId);

    // Câu chưa xóa nếu thuộc khóa của giảng viên; không phải chủ khóa coi như không tồn tại
    Optional<Question> findByIdAndCourse_Teacher_IdAndDeletedAtIsNull(Long id, Long teacherId);

    // Lấy các câu chưa xóa của một khóa theo danh sách id để nối vào đề.
    // Thứ tự trả về không theo ids; service tự sắp lại và so số lượng để phát hiện id sai khóa, đã xóa hoặc không tồn tại.
    List<Question> findAllByIdInAndCourse_IdAndDeletedAtIsNull(Collection<Long> ids, Long courseId);

    // Câu có nằm trong đề ở trạng thái status không (dùng để chặn sửa câu của đề đã xuất bản)
    @Query("""
            SELECT COUNT(eq) > 0 FROM ExerciseQuestion eq
            WHERE eq.question.id = :questionId AND eq.exercise.status = :status
            """)
    boolean existsInExerciseWithStatus(@Param("questionId") Long questionId,
                                       @Param("status") ExerciseStatus status);

    // Câu có nằm trong đề nào không (dùng để chặn đổi loại câu)
    @Query("SELECT COUNT(eq) > 0 FROM ExerciseQuestion eq WHERE eq.question.id = :questionId")
    boolean existsInAnyExercise(@Param("questionId") Long questionId);

    // Số đề đang dùng từng câu, một query cho cả trang danh sách
    @Query("""
            SELECT eq.question.id AS questionId, COUNT(eq) AS exerciseCount
            FROM ExerciseQuestion eq
            WHERE eq.question.id IN :questionIds
            GROUP BY eq.question.id
            """)
    List<ExerciseCount> countExercisesByQuestionIds(@Param("questionIds") Collection<Long> questionIds);

    // Câu chưa xóa của một khóa theo loại câu (bộ ôn tập lấy câu trắc nghiệm)
    List<Question> findByCourse_IdAndDeletedAtIsNullAndQuestionTypeIn(Long courseId, Collection<QuestionType> types);

    // Câu trắc nghiệm (có ít nhất 2 lựa chọn) trong các đề đã xuất bản của một bài học: nguồn đề kiểm tra vượt
    @Query("""
            SELECT DISTINCT q FROM ExerciseQuestion eq
            JOIN eq.question q
            WHERE eq.exercise.lesson.id = :lessonId
              AND eq.exercise.status = :status
              AND q.deletedAt IS NULL
              AND q.questionType IN :types
              AND SIZE(q.options) >= 2
            """)
    List<Question> findChoiceQuestionsOfLesson(@Param("lessonId") Long lessonId,
                                               @Param("status") ExerciseStatus status,
                                               @Param("types") Collection<QuestionType> types);

    // Số câu như trên theo từng bài, một query cho cả lộ trình
    @Query("""
            SELECT eq.exercise.lesson.id AS lessonId, COUNT(DISTINCT q.id) AS questionCount
            FROM ExerciseQuestion eq
            JOIN eq.question q
            WHERE eq.exercise.lesson.id IN :lessonIds
              AND eq.exercise.status = :status
              AND q.deletedAt IS NULL
              AND q.questionType IN :types
              AND SIZE(q.options) >= 2
            GROUP BY eq.exercise.lesson.id
            """)
    List<LessonQuestionCount> countChoiceQuestionsByLessons(@Param("lessonIds") Collection<Long> lessonIds,
                                                            @Param("status") ExerciseStatus status,
                                                            @Param("types") Collection<QuestionType> types);

    // Số câu chưa xóa của một khóa theo cặp (loại, độ khó); service cộng dồn theo từng chiều
    @Query("""
            SELECT q.questionType AS questionType, q.difficulty AS difficulty, COUNT(q) AS questionCount
            FROM Question q
            WHERE q.course.id = :courseId AND q.deletedAt IS NULL
            GROUP BY q.questionType, q.difficulty
            """)
    List<TypeDifficultyCount> countByTypeAndDifficulty(@Param("courseId") Long courseId);

    interface TypeDifficultyCount {
        QuestionType getQuestionType();

        Difficulty getDifficulty();

        Long getQuestionCount();
    }

    interface LessonQuestionCount {
        Long getLessonId();

        Long getQuestionCount();
    }

    // Tag của nhiều câu, kể cả câu đã xóa mềm (bài nộp cũ vẫn trỏ tới)
    @Query("SELECT q.id AS id, q.tag AS tag FROM Question q WHERE q.id IN :ids")
    List<QuestionTag> findTagsByIds(@Param("ids") Collection<Long> ids);

    interface QuestionTag {
        Long getId();

        String getTag();
    }

    interface ExerciseCount {
        Long getQuestionId();

        Long getExerciseCount();
    }
}
