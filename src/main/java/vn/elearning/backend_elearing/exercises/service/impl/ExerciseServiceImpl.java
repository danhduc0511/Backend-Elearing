package vn.elearning.backend_elearing.exercises.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.elearning.backend_elearing.comon.dto.PageResponse;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;
import vn.elearning.backend_elearing.course.entity.Course;
import vn.elearning.backend_elearing.course.entity.Lesson;
import vn.elearning.backend_elearing.course.repository.LessonRepository;
import vn.elearning.backend_elearing.exercises.dto.request.CreateExerciseRequest;
import vn.elearning.backend_elearing.exercises.dto.request.QuestionRequest;
import vn.elearning.backend_elearing.exercises.dto.request.UpdateExerciseStatusRequest;
import vn.elearning.backend_elearing.exercises.dto.response.ExerciseDetailResponse;
import vn.elearning.backend_elearing.exercises.dto.response.ExerciseSummaryResponse;
import vn.elearning.backend_elearing.exercises.dto.response.QuestionDetail;
import vn.elearning.backend_elearing.exercises.dto.response.QuestionOptionDetail;
import vn.elearning.backend_elearing.exercises.entity.Exercise;
import vn.elearning.backend_elearing.exercises.entity.ExerciseQuestion;
import vn.elearning.backend_elearing.exercises.entity.Question;
import vn.elearning.backend_elearing.exercises.enums.Difficulty;
import vn.elearning.backend_elearing.exercises.enums.ExerciseStatus;
import vn.elearning.backend_elearing.exercises.enums.ExerciseType;
import vn.elearning.backend_elearing.exercises.enums.QuestionType;
import vn.elearning.backend_elearing.exercises.repository.ExerciseRepository;
import vn.elearning.backend_elearing.exercises.repository.QuestionRepository;
import vn.elearning.backend_elearing.exercises.service.ExerciseService;
import vn.elearning.backend_elearing.exercises.service.QuestionRules;
import vn.elearning.backend_elearing.user.entity.User;
import vn.elearning.backend_elearing.user.enums.UserRole;
import vn.elearning.backend_elearing.user.repository.UserRepository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ExerciseServiceImpl implements ExerciseService {

    private static final Set<String> SORT_FIELDS = Set.of("id", "title", "timeLimit", "maxScore", "createdAt", "updatedAt");

    private final ExerciseRepository exerciseRepository;
    private final QuestionRepository questionRepository;
    private final QuestionRules questionRules;
    private final LessonRepository lessonRepository;
    private final UserRepository userRepository;

    // Giảng viên chủ khóa tạo đề, trạng thái DRAFT
    @Override
    @Transactional
    public ExerciseDetailResponse createExercise(CreateExerciseRequest request, Long userId) {
        // 1. Chỉ giảng viên được tạo đề
        User teacher = userRepository.findById(userId)
                .orElseThrow(() -> new AppException(ErrorCode.USER_NOT_FOUND));
        if (teacher.getRole() != UserRole.TEACHER) {
            throw new AppException(ErrorCode.FORBIDDEN);
        }

        // 2. Bài học phải thuộc khóa học của giảng viên này
        Lesson lesson = lessonRepository.findWithCourseById(request.lessonId())
                .orElseThrow(() -> new AppException(ErrorCode.LESSON_NOT_FOUND));
        if (!lesson.getChapter().getCourse().getTeacher().getId().equals(userId)) {
            throw new AppException(ErrorCode.FORBIDDEN);
        }

        // 3. Kiểm tra các luật phụ thuộc loại đề và loại câu
        validateQuestions(request);

        // 4. Dựng đề: trạng thái DRAFT, thứ tự theo vị trí trong mảng, tổng điểm do backend tính
        Exercise exercise = Exercise.builder()
                .lesson(lesson)
                .createdBy(teacher)
                .title(request.title().strip())
                .description(stripToNull(request.description()))
                .exerciseType(request.exerciseType())
                .difficulty(request.difficulty())
                .timeLimit(request.timeLimit())
                .status(ExerciseStatus.DRAFT)
                .maxScore(BigDecimal.ZERO)
                .build();

        // 5. Câu soạn tay được lưu vào ngân hàng của khóa trước, rồi nối vào đề theo thứ tự trong mảng
        Course course = lesson.getChapter().getCourse();
        List<Question> questions = questionRepository.saveAll(request.questions().stream()
                .map(questionRequest -> questionRules.toQuestion(questionRequest, course, teacher, request.difficulty()))
                .toList());

        BigDecimal maxScore = BigDecimal.ZERO;
        for (int i = 0; i < questions.size(); i++) {
            Question question = questions.get(i);
            exercise.getExerciseQuestions().add(ExerciseQuestion.builder()
                    .exercise(exercise)
                    .question(question)
                    .orderIndex(i + 1)
                    .score(question.getScore())
                    .build());
            maxScore = maxScore.add(question.getScore());
        }
        exercise.setMaxScore(maxScore);

        // 6. Lưu đề (cascade dòng nối) rồi trả chi tiết
        return toDetailResponse(exerciseRepository.save(exercise));
    }

    // Danh sách đề của giảng viên, phân trang, lọc
    @Override
    @Transactional(readOnly = true)
    public PageResponse<ExerciseSummaryResponse> getExercises(
            Long userId, Long courseId, Long lessonId,
            ExerciseStatus status, ExerciseType exerciseType, Difficulty difficulty,
            int page, int size, String sortBy, String direction) {
        // 1. Kiểm tra tham số phân trang và sắp xếp
        if (page <= 0 || size <= 0
                || sortBy == null || !SORT_FIELDS.contains(sortBy)
                || (!"asc".equalsIgnoreCase(direction) && !"desc".equalsIgnoreCase(direction))) {
            throw new AppException(ErrorCode.INVALID_REQUEST);
        }
        Sort sort = "asc".equalsIgnoreCase(direction)
                ? Sort.by(sortBy).ascending()
                : Sort.by(sortBy).descending();
        Pageable pageable = PageRequest.of(page - 1, size, sort);

        // 2. Chỉ giảng viên, chỉ xem đề trong khóa của mình
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new AppException(ErrorCode.USER_NOT_FOUND));
        if (user.getRole() != UserRole.TEACHER) {
            throw new AppException(ErrorCode.FORBIDDEN);
        }

        // 3. Truy vấn trang đề (đã fetch bài học, chương, khóa học)
        Page<Exercise> exercisePage = exerciseRepository
                .search(userId, courseId, lessonId, status, exerciseType, difficulty, pageable);

        // 4. Đếm số câu của cả trang bằng một query tổng hợp
        Map<Long, Long> questionCounts = countQuestions(exercisePage.getContent());
        Page<ExerciseSummaryResponse> exercises = exercisePage.map(exercise ->
                toSummaryResponse(exercise, questionCounts.getOrDefault(exercise.getId(), 0L).intValue()));

        return new PageResponse<>(
                exercises.getContent(),
                exercises.getNumber() + 1,
                exercises.getSize(),
                exercises.getTotalElements(),
                exercises.getTotalPages()
        );
    }

    // Chi tiết đề kèm đáp án, chỉ chủ khóa
    @Override
    @Transactional(readOnly = true)
    public ExerciseDetailResponse getExerciseDetail(Long exerciseId, Long userId) {
        // 1. Chỉ lấy đề thuộc khóa của giảng viên; không phải chủ khóa coi như không tồn tại
        Exercise exercise = exerciseRepository.findByIdAndLesson_Chapter_Course_Teacher_Id(exerciseId, userId)
                .orElseThrow(() -> new AppException(ErrorCode.EXERCISE_NOT_FOUND));

        // 2. Trả chi tiết có câu hỏi, đáp án, rubric
        return toDetailResponse(exercise);
    }

    // Chủ khóa đổi trạng thái đề: xuất bản, ẩn, mở lại
    @Override
    @Transactional
    public ExerciseDetailResponse updateExerciseStatus(
            Long exerciseId, UpdateExerciseStatusRequest request, Long userId) {
        // 1. Chỉ lấy đề thuộc khóa của giảng viên; không phải chủ khóa coi như không tồn tại
        Exercise exercise = exerciseRepository.findByIdAndLesson_Chapter_Course_Teacher_Id(exerciseId, userId)
                .orElseThrow(() -> new AppException(ErrorCode.EXERCISE_NOT_FOUND));

        // 2. Trùng trạng thái hiện tại thì trả luôn, không báo lỗi
        ExerciseStatus target = request.status();
        if (exercise.getStatus() == target) {
            return toDetailResponse(exercise);
        }

        // 3. Chỉ cho DRAFT → PUBLISHED, PUBLISHED → ARCHIVED, ARCHIVED → PUBLISHED
        if (!canTransition(exercise.getStatus(), target)) {
            throw new AppException(ErrorCode.EXERCISE_INVALID_STATUS_TRANSITION);
        }

        // 4. Cập nhật trạng thái rồi trả chi tiết
        exercise.setStatus(target);
        exerciseRepository.save(exercise);
        return toDetailResponse(exercise);
    }

    // Cặp chuyển trạng thái hợp lệ; không quay về DRAFT sau khi đã xuất bản
    private boolean canTransition(ExerciseStatus from, ExerciseStatus to) {
        return switch (from) {
            case DRAFT, ARCHIVED -> to == ExerciseStatus.PUBLISHED;
            case PUBLISHED -> to == ExerciseStatus.ARCHIVED;
        };
    }

    // Kiểm tra từng câu: đúng loại đề và hợp lệ theo luật chung
    private void validateQuestions(CreateExerciseRequest request) {
        for (QuestionRequest question : request.questions()) {
            if (!questionRules.matchesExerciseType(question.questionType(), request.exerciseType())) {
                throw new AppException(ErrorCode.EXERCISE_INVALID_QUESTION);
            }
            questionRules.validate(question);
        }
    }

    // Map đề sang DTO chi tiết
    private ExerciseDetailResponse toDetailResponse(Exercise exercise) {
        return ExerciseDetailResponse.builder()
                .id(String.valueOf(exercise.getId()))
                .lessonId(String.valueOf(exercise.getLesson().getId()))
                .title(exercise.getTitle())
                .description(exercise.getDescription())
                .exerciseType(exercise.getExerciseType())
                .difficulty(exercise.getDifficulty())
                .timeLimit(exercise.getTimeLimit())
                .maxScore(exercise.getMaxScore())
                .status(exercise.getStatus())
                .createdAt(exercise.getCreatedAt())
                .updatedAt(exercise.getUpdatedAt())
                .questions(exercise.getExerciseQuestions().stream().map(this::toQuestionDetail).toList())
                .build();
    }

    // Map câu trong đề sang DTO kèm đáp án; thứ tự và điểm lấy theo đề
    private QuestionDetail toQuestionDetail(ExerciseQuestion exerciseQuestion) {
        Question question = exerciseQuestion.getQuestion();
        List<QuestionOptionDetail> options = question.getQuestionType() == QuestionType.ESSAY
                ? null
                : question.getOptions().stream()
                .map(option -> QuestionOptionDetail.builder()
                        .id(String.valueOf(option.getId()))
                        .orderIndex(option.getOrderIndex())
                        .content(option.getContent())
                        .isCorrect(option.getIsCorrect())
                        .build())
                .toList();

        return QuestionDetail.builder()
                .id(String.valueOf(question.getId()))
                .content(question.getContent())
                .questionType(question.getQuestionType())
                .score(exerciseQuestion.getScore())
                .orderIndex(exerciseQuestion.getOrderIndex())
                .explanation(question.getExplanation())
                .rubric(question.getRubric())
                .options(options)
                .build();
    }

    // Đếm số câu của cả trang bằng một query
    private Map<Long, Long> countQuestions(List<Exercise> exercises) {
        if (exercises.isEmpty()) {
            return Map.of();
        }
        List<Long> exerciseIds = exercises.stream().map(Exercise::getId).toList();
        return exerciseRepository.countQuestionsByExerciseIds(exerciseIds).stream()
                .collect(Collectors.toMap(
                        ExerciseRepository.QuestionCount::getExerciseId,
                        ExerciseRepository.QuestionCount::getQuestionCount));
    }

    // Map đề sang DTO tóm tắt cho danh sách
    private ExerciseSummaryResponse toSummaryResponse(Exercise exercise, int questionCount) {
        Lesson lesson = exercise.getLesson();
        Course course = lesson.getChapter().getCourse();
        return ExerciseSummaryResponse.builder()
                .id(String.valueOf(exercise.getId()))
                .title(exercise.getTitle())
                .lessonId(String.valueOf(lesson.getId()))
                .lessonName(lesson.getLessonName())
                .courseId(String.valueOf(course.getId()))
                .courseTitle(course.getTitle())
                .exerciseType(exercise.getExerciseType())
                .difficulty(exercise.getDifficulty())
                .timeLimit(exercise.getTimeLimit())
                .status(exercise.getStatus())
                .questionCount(questionCount)
                .maxScore(exercise.getMaxScore())
                .updatedAt(exercise.getUpdatedAt())
                .build();
    }

    // Trim chuỗi, rỗng thì trả null
    private String stripToNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.strip();
    }
}
