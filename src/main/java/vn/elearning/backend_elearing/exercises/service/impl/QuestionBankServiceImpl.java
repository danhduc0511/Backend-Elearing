package vn.elearning.backend_elearing.exercises.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import vn.elearning.backend_elearing.comon.dto.PageResponse;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;
import vn.elearning.backend_elearing.comon.util.TextUtils;
import vn.elearning.backend_elearing.course.entity.Course;
import vn.elearning.backend_elearing.course.entity.Lesson;
import vn.elearning.backend_elearing.course.repository.LessonRepository;
import vn.elearning.backend_elearing.exercises.dto.request.CreateBankQuestionRequest;
import vn.elearning.backend_elearing.exercises.dto.request.QuestionRequest;
import vn.elearning.backend_elearing.exercises.dto.request.UpdateBankQuestionRequest;
import vn.elearning.backend_elearing.exercises.dto.response.BankQuestionResponse;
import vn.elearning.backend_elearing.exercises.dto.response.BankQuestionSummaryResponse;
import vn.elearning.backend_elearing.exercises.dto.response.QuestionCountsResponse;
import vn.elearning.backend_elearing.exercises.dto.response.QuestionImportResponse;
import vn.elearning.backend_elearing.exercises.entity.Question;
import vn.elearning.backend_elearing.exercises.enums.Difficulty;
import vn.elearning.backend_elearing.exercises.enums.ExerciseStatus;
import vn.elearning.backend_elearing.exercises.enums.QuestionType;
import vn.elearning.backend_elearing.exercises.excel.QuestionExcelReader;
import vn.elearning.backend_elearing.exercises.enums.QuestionImportType;
import vn.elearning.backend_elearing.exercises.excel.QuestionExcelTemplate;
import vn.elearning.backend_elearing.exercises.mapper.QuestionMapper;
import vn.elearning.backend_elearing.exercises.repository.QuestionRepository;
import vn.elearning.backend_elearing.exercises.service.ExerciseAccess;
import vn.elearning.backend_elearing.exercises.service.PagingRules;
import vn.elearning.backend_elearing.exercises.service.QuestionBankService;
import vn.elearning.backend_elearing.exercises.service.QuestionRules;
import vn.elearning.backend_elearing.user.entity.User;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class QuestionBankServiceImpl implements QuestionBankService {

    private static final int MAX_PAGE_SIZE = 100;
    private static final Set<String> SORT_FIELDS = Set.of("id", "score", "difficulty", "createdAt", "updatedAt");

    private final QuestionRepository questionRepository;
    private final LessonRepository lessonRepository;
    private final ExerciseAccess exerciseAccess;
    private final QuestionRules questionRules;
    private final QuestionMapper questionMapper;
    private final QuestionExcelReader questionExcelReader;
    private final QuestionExcelTemplate questionExcelTemplate;

    // Giảng viên chủ khóa thêm một câu vào ngân hàng của khóa
    @Override
    @Transactional
    public BankQuestionResponse createQuestion(CreateBankQuestionRequest request, Long userId) {
        // 1. Chỉ giảng viên; khóa phải thuộc giảng viên này, không thì coi như không tồn tại
        User teacher = exerciseAccess.requireTeacher(userId);
        Course course = exerciseAccess.findOwnedCourse(request.courseId(), userId);

        // 2. Bài (nếu có) phải thuộc khóa này
        Lesson lesson = findLessonOfCourse(request.lessonId(), course.getId());

        // 3. Kiểm tra câu theo luật chung rồi lưu
        questionRules.validate(request.question());
        Question question = questionMapper.toEntity(request.question(), course, teacher, request.difficulty(), request.tag());
        question.setLesson(lesson);
        return questionMapper.toBankResponse(questionRepository.save(question), 0);
    }

    // Danh sách câu chưa xóa trong các khóa của giảng viên, phân trang, lọc
    @Override
    @Transactional(readOnly = true)
    public PageResponse<BankQuestionSummaryResponse> getQuestions(
            Long userId, Long courseId, Long chapterId, Long lessonId, boolean unassigned, QuestionType questionType,
            Difficulty difficulty, String tag, String keyword, int page, int size, String sortBy, String direction) {
        // 1. Kiểm tra tham số phân trang và sắp xếp
        Pageable pageable = PagingRules.pageable(page, size, MAX_PAGE_SIZE, sortBy, direction, SORT_FIELDS);

        // 2. Chỉ giảng viên
        exerciseAccess.requireTeacher(userId);

        // 3. Truy vấn trang câu hỏi rồi đếm số đề dùng từng câu bằng một query.
        //    "Chưa gắn bài" loại trừ lọc theo chương/bài nên bỏ hai lọc đó
        Page<Question> questionPage = questionRepository.search(userId, courseId,
                unassigned ? null : chapterId, unassigned ? null : lessonId, unassigned,
                questionType, difficulty, TextUtils.stripToNull(tag), toKeywordPattern(keyword), pageable);
        Map<Long, Long> exerciseCounts = countExercises(questionPage.getContent());
        return PageResponse.from(questionPage.map(question ->
                questionMapper.toBankSummary(question, exerciseCounts.getOrDefault(question.getId(), 0L))));
    }

    // Chi tiết một câu kèm đáp án
    @Override
    @Transactional(readOnly = true)
    public BankQuestionResponse getQuestion(Long questionId, Long userId) {
        Question question = findOwnedQuestion(questionId, userId);
        return questionMapper.toBankResponse(question, countExercises(List.of(question)).getOrDefault(questionId, 0L));
    }

    // Sửa câu; chặn khi câu nằm trong đề đã xuất bản, hoặc đổi loại khi câu đang nằm trong đề
    @Override
    @Transactional
    public BankQuestionResponse updateQuestion(Long questionId, UpdateBankQuestionRequest request, Long userId) {
        // 1. Câu phải thuộc khóa của giảng viên và chưa xóa
        Question question = findOwnedQuestion(questionId, userId);
        QuestionRequest data = request.question();

        // 2. Kiểm tra luật câu và các trường hợp câu đang được đề dùng
        questionRules.validate(data);
        if (questionRepository.existsInExerciseWithStatus(questionId, ExerciseStatus.PUBLISHED)) {
            throw new AppException(ErrorCode.QUESTION_IN_USE);
        }
        if (data.questionType() != question.getQuestionType() && questionRepository.existsInAnyExercise(questionId)) {
            throw new AppException(ErrorCode.QUESTION_IN_USE);
        }

        // 3. Xóa lựa chọn và test cũ, flush trước để bản mới không trùng (question_id, order_index)
        question.getOptions().clear();
        question.getTestCases().clear();
        questionRepository.flush();

        // 4. Ghi đè nội dung, lựa chọn mới và bài (trong cùng khóa)
        questionMapper.updateEntity(question, data, request.difficulty(), request.tag());
        question.setLesson(findLessonOfCourse(request.lessonId(), question.getCourse().getId()));

        Question saved = questionRepository.saveAndFlush(question);
        return questionMapper.toBankResponse(saved, countExercises(List.of(saved)).getOrDefault(questionId, 0L));
    }

    // Xóa mềm: câu ẩn khỏi ngân hàng, đề đang chứa câu vẫn dùng được
    @Override
    @Transactional
    public void deleteQuestion(Long questionId, Long userId) {
        Question question = findOwnedQuestion(questionId, userId);
        question.setDeletedAt(Instant.now());
        questionRepository.save(question);
    }

    // Import Excel vào ngân hàng của khóa: một dòng lỗi thì không lưu câu nào (reader ném lỗi trước khi lưu)
    @Override
    @Transactional
    public QuestionImportResponse importQuestions(Long courseId, Long lessonId, QuestionImportType type, MultipartFile file,
                                                  Long userId) {
        // 1. Chỉ giảng viên chủ khóa; bài (nếu có) phải thuộc khóa
        User teacher = exerciseAccess.requireTeacher(userId);
        Course course = exerciseAccess.findOwnedCourse(courseId, userId);
        Lesson lesson = findLessonOfCourse(lessonId, course.getId());

        // 2. Đọc và kiểm tra toàn bộ file
        List<Question> questions = questionExcelReader.read(file, type).stream()
                .map(row -> {
                    Question question = questionMapper.toEntity(row.question(), course, teacher, row.difficulty(), row.tag());
                    question.setLesson(lesson);
                    return question;
                })
                .toList();

        // 3. Lưu tất cả trong một transaction, trả id theo thứ tự dòng
        List<String> ids = questionRepository.saveAll(questions).stream()
                .map(question -> String.valueOf(question.getId()))
                .toList();
        return new QuestionImportResponse(ids.size(), ids);
    }

    // Số câu theo từng bài của một khóa, kèm số câu chưa gắn bài, để hiện trên cây Chương → Bài
    @Override
    @Transactional(readOnly = true)
    public QuestionCountsResponse countQuestions(Long courseId, Long userId) {
        // 1. Chỉ giảng viên chủ khóa
        exerciseAccess.requireTeacher(userId);
        exerciseAccess.findOwnedCourse(courseId, userId);

        // 2. Một query gom theo bài; dòng lessonId null là câu chưa gắn bài
        long total = 0;
        long unassigned = 0;
        List<QuestionCountsResponse.LessonCount> lessons = new ArrayList<>();
        for (QuestionRepository.LessonQuestionCount row : questionRepository.countByLessonOfCourse(courseId)) {
            long count = row.getQuestionCount();
            total += count;
            if (row.getLessonId() == null) {
                unassigned = count;
            } else {
                lessons.add(new QuestionCountsResponse.LessonCount(String.valueOf(row.getLessonId()), count));
            }
        }
        return new QuestionCountsResponse(String.valueOf(courseId), total, unassigned, lessons);
    }

    @Override
    public byte[] getImportTemplate(QuestionImportType type) {
        return questionExcelTemplate.build(type);
    }

    // Bài của khóa courseId, null nếu không chọn bài; bài không có hoặc thuộc khóa khác thì báo lỗi
    private Lesson findLessonOfCourse(Long lessonId, Long courseId) {
        if (lessonId == null) {
            return null;
        }
        return lessonRepository.findWithCourseById(lessonId)
                .filter(lesson -> lesson.getChapter().getCourse().getId().equals(courseId))
                .orElseThrow(() -> new AppException(ErrorCode.QUESTION_LESSON_NOT_IN_COURSE));
    }

    // Câu chưa xóa thuộc khóa của giảng viên; người khác nhận lỗi không tìm thấy
    private Question findOwnedQuestion(Long questionId, Long userId) {
        return questionRepository.findByIdAndCourse_Teacher_IdAndDeletedAtIsNull(questionId, userId)
                .orElseThrow(() -> new AppException(ErrorCode.QUESTION_NOT_FOUND));
    }

    // Mẫu LIKE cho từ khóa: viết thường, escape %, _ và ! bằng '!' (khớp ESCAPE '!' trong query); trống thì "%"
    private String toKeywordPattern(String keyword) {
        String value = TextUtils.stripToNull(keyword);
        if (value == null) {
            return "%";
        }
        String escaped = value.toLowerCase(Locale.ROOT)
                .replace("!", "!!")
                .replace("%", "!%")
                .replace("_", "!_");
        return "%" + escaped + "%";
    }

    private Map<Long, Long> countExercises(List<Question> questions) {
        if (questions.isEmpty()) {
            return Map.of();
        }
        List<Long> ids = questions.stream().map(Question::getId).toList();
        return questionRepository.countExercisesByQuestionIds(ids).stream()
                .collect(Collectors.toMap(QuestionRepository.ExerciseCount::getQuestionId,
                        QuestionRepository.ExerciseCount::getExerciseCount));
    }
}
