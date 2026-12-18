package vn.elearning.backend_elearing.exercises.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.elearning.backend_elearing.comon.dto.PageResponse;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;
import vn.elearning.backend_elearing.comon.util.TextUtils;
import vn.elearning.backend_elearing.course.entity.Course;
import vn.elearning.backend_elearing.course.entity.Lesson;
import vn.elearning.backend_elearing.course.enums.EnrollmentStatus;
import vn.elearning.backend_elearing.course.repository.LessonRepository;
import vn.elearning.backend_elearing.exercises.dto.request.AddExerciseQuestionsRequest;
import vn.elearning.backend_elearing.exercises.dto.request.CreateExerciseRequest;
import vn.elearning.backend_elearing.exercises.dto.request.ExerciseBankQuestionRequest;
import vn.elearning.backend_elearing.exercises.dto.request.QuestionRequest;
import vn.elearning.backend_elearing.exercises.dto.request.UpdateExerciseStatusRequest;
import vn.elearning.backend_elearing.exercises.dto.response.ExerciseDetailResponse;
import vn.elearning.backend_elearing.exercises.dto.response.ExerciseSummaryResponse;
import vn.elearning.backend_elearing.exercises.entity.Exercise;
import vn.elearning.backend_elearing.exercises.entity.ExerciseQuestion;
import vn.elearning.backend_elearing.exercises.entity.Question;
import vn.elearning.backend_elearing.exercises.enums.Difficulty;
import vn.elearning.backend_elearing.exercises.enums.ExerciseStatus;
import vn.elearning.backend_elearing.exercises.enums.ExerciseType;
import vn.elearning.backend_elearing.exercises.mapper.ExerciseMapper;
import vn.elearning.backend_elearing.exercises.mapper.QuestionMapper;
import vn.elearning.backend_elearing.exercises.repository.ExerciseRepository;
import vn.elearning.backend_elearing.exercises.repository.QuestionRepository;
import vn.elearning.backend_elearing.exercises.service.ExerciseAccess;
import vn.elearning.backend_elearing.exercises.service.ExerciseService;
import vn.elearning.backend_elearing.exercises.service.PagingRules;
import vn.elearning.backend_elearing.exercises.service.QuestionRules;
import vn.elearning.backend_elearing.user.entity.User;
import vn.elearning.backend_elearing.user.enums.UserRole;

import java.math.BigDecimal;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ExerciseServiceImpl implements ExerciseService {

    private static final int MAX_QUESTIONS = 100;
    private static final Set<String> SORT_FIELDS = Set.of("id", "title", "timeLimit", "maxScore", "createdAt", "updatedAt");
    private static final Set<EnrollmentStatus> ENROLLED_STATUSES = Set.of(EnrollmentStatus.ACTIVE, EnrollmentStatus.COMPLETED);

    private final ExerciseRepository exerciseRepository;
    private final QuestionRepository questionRepository;
    private final QuestionRules questionRules;
    private final QuestionMapper questionMapper;
    private final ExerciseMapper exerciseMapper;
    private final LessonRepository lessonRepository;
    private final ExerciseAccess exerciseAccess;

    // Giảng viên chủ khóa tạo đề, trạng thái DRAFT
    @Override
    @Transactional
    public ExerciseDetailResponse createExercise(CreateExerciseRequest request, Long userId) {
        // 1. Chỉ giảng viên được tạo đề
        User teacher = exerciseAccess.requireTeacher(userId);

        // 2. Bài học phải thuộc khóa học của giảng viên này
        Lesson lesson = lessonRepository.findWithCourseById(request.lessonId())
                .orElseThrow(() -> new AppException(ErrorCode.LESSON_NOT_FOUND));
        if (!lesson.getChapter().getCourse().getTeacher().getId().equals(userId)) {
            throw new AppException(ErrorCode.FORBIDDEN);
        }

        // 3. Gom hai nguồn câu (tổng 1–100), kiểm tra câu soạn tay và câu lấy từ ngân hàng của khóa
        List<QuestionRequest> manualQuestions = request.questions() == null ? List.of() : request.questions();
        List<ExerciseBankQuestionRequest> bankRequests = request.bankQuestions() == null ? List.of() : request.bankQuestions();
        int total = manualQuestions.size() + bankRequests.size();
        if (total == 0 || total > MAX_QUESTIONS) {
            throw new AppException(ErrorCode.EXERCISE_INVALID_QUESTION);
        }
        validateQuestions(manualQuestions, request.exerciseType());
        Course course = lesson.getChapter().getCourse();
        List<Question> bankQuestions = loadBankQuestions(bankRequests, course.getId(), request.exerciseType(), Set.of());

        // 4. Dựng đề: trạng thái DRAFT, tổng điểm do backend tính
        Exercise exercise = Exercise.builder()
                .lesson(lesson)
                .createdBy(teacher)
                .title(request.title().strip())
                .description(TextUtils.stripToNull(request.description()))
                .exerciseType(request.exerciseType())
                .difficulty(request.difficulty())
                .timeLimit(request.timeLimit())
                .status(ExerciseStatus.DRAFT)
                .maxScore(BigDecimal.ZERO)
                .build();

        // 5. Câu soạn tay lưu vào ngân hàng rồi nối trước; câu ngân hàng nối sau, theo thứ tự gửi lên
        if (!manualQuestions.isEmpty()) {
            questionRepository.saveAll(manualQuestions.stream()
                            .map(question -> {
                                // Câu soạn tay trong đề vào ngân hàng, gắn luôn bài của đề
                                Question saved = questionMapper.toEntity(question, course, teacher, request.difficulty(), null);
                                saved.setLesson(lesson);
                                return saved;
                            })
                            .toList())
                    .forEach(question -> appendQuestion(exercise, question, null));
        }
        for (int i = 0; i < bankQuestions.size(); i++) {
            appendQuestion(exercise, bankQuestions.get(i), bankRequests.get(i).score());
        }

        // 6. Lưu đề (cascade dòng nối) rồi trả chi tiết
        return exerciseMapper.toDetailResponse(exerciseRepository.save(exercise));
    }

    // Danh sách đề: giảng viên xem đề trong khóa của mình; học viên xem đề đã xuất bản trong khóa đã ghi danh
    @Override
    @Transactional(readOnly = true)
    public PageResponse<ExerciseSummaryResponse> getExercises(
            Long userId, Long courseId, Long lessonId,
            ExerciseStatus status, ExerciseType exerciseType, Difficulty difficulty,
            int page, int size, String sortBy, String direction) {
        // 1. Kiểm tra tham số phân trang và sắp xếp
        Pageable pageable = PagingRules.pageable(page, size, PagingRules.NO_MAX_SIZE, sortBy, direction, SORT_FIELDS);

        // 2. Chỉ giảng viên hoặc học viên
        User user = exerciseAccess.requireTeacherOrStudent(userId);

        // 3. Truy vấn trang đề theo vai trò (đã fetch bài học, chương, khóa học)
        Page<Exercise> exercisePage;
        if (user.getRole() == UserRole.STUDENT) {
            if (status != null && status != ExerciseStatus.PUBLISHED) {
                return PageResponse.from(Page.empty(pageable));
            }
            exercisePage = exerciseRepository.searchForStudent(
                    userId, ENROLLED_STATUSES, courseId, lessonId, exerciseType, difficulty, pageable);
        } else {
            exercisePage = exerciseRepository
                    .search(userId, courseId, lessonId, status, exerciseType, difficulty, pageable);
        }

        // 4. Đếm số câu của cả trang bằng một query tổng hợp
        Map<Long, Long> questionCounts = countQuestions(exercisePage.getContent());
        return PageResponse.from(exercisePage.map(exercise ->
                exerciseMapper.toSummaryResponse(exercise, questionCounts.getOrDefault(exercise.getId(), 0L).intValue())));
    }

    // Chi tiết đề kèm đáp án, chỉ chủ khóa
    @Override
    @Transactional(readOnly = true)
    public ExerciseDetailResponse getExerciseDetail(Long exerciseId, Long userId) {
        // 1. Chỉ lấy đề thuộc khóa của giảng viên; không phải chủ khóa coi như không tồn tại
        Exercise exercise = exerciseRepository.findByIdAndLesson_Chapter_Course_Teacher_Id(exerciseId, userId)
                .orElseThrow(() -> new AppException(ErrorCode.EXERCISE_NOT_FOUND));

        // 2. Trả chi tiết có câu hỏi, đáp án, rubric
        return exerciseMapper.toDetailResponse(exercise);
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
            return exerciseMapper.toDetailResponse(exercise);
        }

        // 3. Chỉ cho DRAFT → PUBLISHED, PUBLISHED → ARCHIVED, ARCHIVED → PUBLISHED
        if (!canTransition(exercise.getStatus(), target)) {
            throw new AppException(ErrorCode.EXERCISE_INVALID_STATUS_TRANSITION);
        }

        // 4. Cập nhật trạng thái rồi trả chi tiết
        exercise.setStatus(target);
        exerciseRepository.save(exercise);
        return exerciseMapper.toDetailResponse(exercise);
    }

    // Nối thêm câu ngân hàng vào cuối đề bản nháp, cập nhật tổng điểm
    @Override
    @Transactional
    public ExerciseDetailResponse addQuestions(Long exerciseId, AddExerciseQuestionsRequest request, Long userId) {
        // 1. Đề thuộc khóa của giảng viên; khóa dòng đề để hai lần nối đồng thời không trùng thứ tự
        Exercise exercise = exerciseRepository.findForUpdate(exerciseId, userId)
                .orElseThrow(() -> new AppException(ErrorCode.EXERCISE_NOT_FOUND));

        // 2. Chỉ đề bản nháp; tổng sau khi nối tối đa 100 câu
        if (exercise.getStatus() != ExerciseStatus.DRAFT) {
            throw new AppException(ErrorCode.EXERCISE_NOT_EDITABLE);
        }
        List<ExerciseBankQuestionRequest> bankRequests = request.bankQuestions();
        if (exercise.getExerciseQuestions().size() + bankRequests.size() > MAX_QUESTIONS) {
            throw new AppException(ErrorCode.EXERCISE_INVALID_QUESTION);
        }

        // 3. Câu cùng khóa, chưa xóa, đúng loại đề, chưa có trong đề
        Set<Long> existingIds = exercise.getExerciseQuestions().stream()
                .map(link -> link.getQuestion().getId())
                .collect(Collectors.toSet());
        Long courseId = exercise.getLesson().getChapter().getCourse().getId();
        List<Question> questions = loadBankQuestions(bankRequests, courseId, exercise.getExerciseType(), existingIds);

        // 4. Nối vào cuối đề rồi lưu
        for (int i = 0; i < questions.size(); i++) {
            appendQuestion(exercise, questions.get(i), bankRequests.get(i).score());
        }
        return exerciseMapper.toDetailResponse(exerciseRepository.save(exercise));
    }

    // Lấy câu ngân hàng theo đúng thứ tự gửi lên. Trùng, đã có trong đề, sai loại → EXERCISE_INVALID_QUESTION;
    // không thuộc khóa hoặc đã xóa → QUESTION_NOT_FOUND
    private List<Question> loadBankQuestions(List<ExerciseBankQuestionRequest> requests, Long courseId,
                                             ExerciseType exerciseType, Set<Long> existingIds) {
        if (requests.isEmpty()) {
            return List.of();
        }
        List<Long> ids = requests.stream().map(ExerciseBankQuestionRequest::questionId).toList();
        if (new HashSet<>(ids).size() != ids.size() || ids.stream().anyMatch(existingIds::contains)) {
            throw new AppException(ErrorCode.EXERCISE_INVALID_QUESTION);
        }
        Map<Long, Question> found = questionRepository.findAllByIdInAndCourse_IdAndDeletedAtIsNull(ids, courseId).stream()
                .collect(Collectors.toMap(Question::getId, Function.identity()));
        if (found.size() != ids.size()) {
            throw new AppException(ErrorCode.QUESTION_NOT_FOUND);
        }
        List<Question> questions = ids.stream().map(found::get).toList();
        if (questions.stream().anyMatch(question -> !questionRules.matchesExerciseType(question.getQuestionType(), exerciseType))) {
            throw new AppException(ErrorCode.EXERCISE_INVALID_QUESTION);
        }
        return questions;
    }

    // Nối một câu vào cuối đề; điểm theo đề, bỏ trống thì lấy điểm mặc định của câu
    private void appendQuestion(Exercise exercise, Question question, BigDecimal score) {
        BigDecimal linkScore = score != null ? score : question.getScore();
        int nextOrder = exercise.getExerciseQuestions().stream()
                .mapToInt(ExerciseQuestion::getOrderIndex)
                .max().orElse(0) + 1;
        exercise.getExerciseQuestions().add(ExerciseQuestion.builder()
                .exercise(exercise)
                .question(question)
                .orderIndex(nextOrder)
                .score(linkScore)
                .build());
        exercise.setMaxScore(exercise.getMaxScore().add(linkScore));
    }

    // Cặp chuyển trạng thái hợp lệ; không quay về DRAFT sau khi đã xuất bản
    private boolean canTransition(ExerciseStatus from, ExerciseStatus to) {
        return switch (from) {
            case DRAFT, ARCHIVED -> to == ExerciseStatus.PUBLISHED;
            case PUBLISHED -> to == ExerciseStatus.ARCHIVED;
        };
    }

    // Kiểm tra từng câu: đúng loại đề và hợp lệ theo luật chung
    private void validateQuestions(List<QuestionRequest> questions, ExerciseType exerciseType) {
        for (QuestionRequest question : questions) {
            if (!questionRules.matchesExerciseType(question.questionType(), exerciseType)) {
                throw new AppException(ErrorCode.EXERCISE_INVALID_QUESTION);
            }
            questionRules.validate(question);
        }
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
}
