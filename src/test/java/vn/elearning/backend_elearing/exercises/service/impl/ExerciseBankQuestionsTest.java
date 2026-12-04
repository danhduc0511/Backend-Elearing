package vn.elearning.backend_elearing.exercises.service.impl;

import vn.elearning.backend_elearing.course.repository.CourseRepository;
import vn.elearning.backend_elearing.exercises.service.ExerciseAccess;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;
import vn.elearning.backend_elearing.course.entity.Chapter;
import vn.elearning.backend_elearing.course.entity.Course;
import vn.elearning.backend_elearing.course.entity.Lesson;
import vn.elearning.backend_elearing.course.repository.LessonRepository;
import vn.elearning.backend_elearing.exercises.dto.request.AddExerciseQuestionsRequest;
import vn.elearning.backend_elearing.exercises.dto.request.CreateExerciseRequest;
import vn.elearning.backend_elearing.exercises.dto.request.ExerciseBankQuestionRequest;
import vn.elearning.backend_elearing.exercises.dto.request.OptionRequest;
import vn.elearning.backend_elearing.exercises.dto.request.QuestionRequest;
import vn.elearning.backend_elearing.exercises.dto.response.ExerciseDetailResponse;
import vn.elearning.backend_elearing.exercises.dto.response.QuestionDetail;
import vn.elearning.backend_elearing.exercises.entity.Exercise;
import vn.elearning.backend_elearing.exercises.entity.ExerciseQuestion;
import vn.elearning.backend_elearing.exercises.entity.Question;
import vn.elearning.backend_elearing.exercises.enums.Difficulty;
import vn.elearning.backend_elearing.exercises.enums.ExerciseStatus;
import vn.elearning.backend_elearing.exercises.enums.ExerciseType;
import vn.elearning.backend_elearing.exercises.enums.QuestionType;
import vn.elearning.backend_elearing.exercises.mapper.ExerciseMapper;
import vn.elearning.backend_elearing.exercises.mapper.QuestionMapper;
import vn.elearning.backend_elearing.exercises.repository.ExerciseRepository;
import vn.elearning.backend_elearing.exercises.repository.QuestionRepository;
import vn.elearning.backend_elearing.exercises.service.QuestionRules;
import vn.elearning.backend_elearing.user.entity.User;
import vn.elearning.backend_elearing.user.enums.UserRole;
import vn.elearning.backend_elearing.user.repository.UserRepository;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

// Tạo đề từ ngân hàng (kèm câu soạn tay) và nối thêm câu vào đề bản nháp
@ExtendWith(MockitoExtension.class)
class ExerciseBankQuestionsTest {

    private static final Long TEACHER_ID = 5L;
    private static final Long COURSE_ID = 3L;

    @Mock
    private ExerciseRepository exerciseRepository;
    @Mock
    private QuestionRepository questionRepository;
    @Spy
    private QuestionRules questionRules = new QuestionRules();
    @Spy
    private QuestionMapper questionMapper = new QuestionMapper();
    @Spy
    private ExerciseMapper exerciseMapper = new ExerciseMapper(new QuestionMapper());
    @Mock
    private LessonRepository lessonRepository;
    private final UserRepository userRepository = mock(UserRepository.class);
    private final CourseRepository courseRepository = mock(CourseRepository.class);
    @Spy
    private ExerciseAccess exerciseAccess = new ExerciseAccess(userRepository, courseRepository);
    @InjectMocks
    private ExerciseServiceImpl service;

    private Course course;
    private Lesson lesson;
    private final AtomicLong ids = new AtomicLong(500);

    @BeforeEach
    void setUp() {
        User teacher = User.builder().id(TEACHER_ID).role(UserRole.TEACHER).build();
        course = Course.builder().id(COURSE_ID).title("Java").teacher(teacher).build();
        lesson = Lesson.builder().id(1L).chapter(Chapter.builder().id(2L).course(course).build()).build();
        lenient().when(userRepository.findById(TEACHER_ID)).thenReturn(Optional.of(teacher));
        lenient().when(lessonRepository.findWithCourseById(1L)).thenReturn(Optional.of(lesson));
        lenient().when(exerciseRepository.save(any(Exercise.class))).thenAnswer(invocation -> invocation.getArgument(0));
        lenient().when(questionRepository.saveAll(anyList())).thenAnswer(invocation -> {
            List<Question> questions = invocation.getArgument(0);
            questions.forEach(question -> question.setId(ids.getAndIncrement()));
            return questions;
        });
    }

    @Test
    void createsExerciseWithManualQuestionsFirstThenBankQuestionsInRequestOrder() {
        Question q20 = bankQuestion(20L, QuestionType.SINGLE_CHOICE, "2");
        Question q10 = bankQuestion(10L, QuestionType.MULTIPLE_CHOICE, "1");
        when(questionRepository.findAllByIdInAndCourse_IdAndDeletedAtIsNull(List.of(20L, 10L), COURSE_ID))
                .thenReturn(List.of(q10, q20));

        ExerciseDetailResponse response = service.createExercise(createRequest(
                List.of(manual("Soạn tay")),
                List.of(new ExerciseBankQuestionRequest(20L, new BigDecimal("4")), new ExerciseBankQuestionRequest(10L, null))),
                TEACHER_ID);

        List<QuestionDetail> questions = response.questions();
        assertEquals(List.of("500", "20", "10"), questions.stream().map(QuestionDetail::id).toList());
        assertEquals(List.of(1, 2, 3), questions.stream().map(QuestionDetail::orderIndex).toList());
        // Điểm theo đề: câu 20 đặt 4, câu 10 lấy mặc định 1, câu soạn tay 1.5 → tổng 6.5
        assertEquals(new BigDecimal("4"), questions.get(1).score());
        assertEquals(new BigDecimal("1"), questions.get(2).score());
        assertEquals(0, new BigDecimal("6.5").compareTo(response.maxScore()));
    }

    @Test
    void sameBankQuestionHasOwnScorePerExerciseAndSharedContent() {
        Question shared = bankQuestion(10L, QuestionType.SINGLE_CHOICE, "1");
        when(questionRepository.findAllByIdInAndCourse_IdAndDeletedAtIsNull(List.of(10L), COURSE_ID)).thenReturn(List.of(shared));
        ArgumentCaptor<Exercise> saved = ArgumentCaptor.forClass(Exercise.class);

        service.createExercise(createRequest(null, List.of(new ExerciseBankQuestionRequest(10L, new BigDecimal("2")))), TEACHER_ID);
        service.createExercise(createRequest(null, List.of(new ExerciseBankQuestionRequest(10L, new BigDecimal("5")))), TEACHER_ID);
        verify(exerciseRepository, org.mockito.Mockito.times(2)).save(saved.capture());
        Exercise first = saved.getAllValues().get(0);
        Exercise second = saved.getAllValues().get(1);

        // Điểm theo từng đề
        assertEquals(0, new BigDecimal("2").compareTo(first.getMaxScore()));
        assertEquals(0, new BigDecimal("5").compareTo(second.getMaxScore()));

        // Hai đề trỏ cùng một câu: sửa câu (đề nháp cho phép) thì cả hai đề thấy nội dung mới
        shared.setContent("Nội dung đã sửa");
        assertEquals("Nội dung đã sửa", exerciseMapper.toDetailResponse(first).questions().get(0).content());
        assertEquals("Nội dung đã sửa", exerciseMapper.toDetailResponse(second).questions().get(0).content());
        assertEquals(new BigDecimal("2"), exerciseMapper.toDetailResponse(first).questions().get(0).score());
    }

    @Test
    void createsExerciseFromBankOnlyWithoutSavingNewQuestions() {
        when(questionRepository.findAllByIdInAndCourse_IdAndDeletedAtIsNull(List.of(10L), COURSE_ID))
                .thenReturn(List.of(bankQuestion(10L, QuestionType.SINGLE_CHOICE, "2")));

        ExerciseDetailResponse response = service.createExercise(
                createRequest(null, List.of(new ExerciseBankQuestionRequest(10L, null))), TEACHER_ID);

        assertEquals(1, response.questions().size());
        verify(questionRepository, never()).saveAll(anyList());
    }

    @Test
    void rejectsExerciseWithoutQuestions() {
        AppException exception = assertThrows(AppException.class,
                () -> service.createExercise(createRequest(List.of(), null), TEACHER_ID));

        assertEquals(ErrorCode.EXERCISE_INVALID_QUESTION, exception.getErrorCode());
    }

    @Test
    void rejectsDuplicateBankQuestionIds() {
        AppException exception = assertThrows(AppException.class, () -> service.createExercise(createRequest(null,
                List.of(new ExerciseBankQuestionRequest(10L, null), new ExerciseBankQuestionRequest(10L, null))), TEACHER_ID));

        assertEquals(ErrorCode.EXERCISE_INVALID_QUESTION, exception.getErrorCode());
    }

    @Test
    void rejectsBankQuestionOutsideCourseOrDeleted() {
        when(questionRepository.findAllByIdInAndCourse_IdAndDeletedAtIsNull(List.of(10L, 99L), COURSE_ID))
                .thenReturn(List.of(bankQuestion(10L, QuestionType.SINGLE_CHOICE, "1")));

        AppException exception = assertThrows(AppException.class, () -> service.createExercise(createRequest(null,
                List.of(new ExerciseBankQuestionRequest(10L, null), new ExerciseBankQuestionRequest(99L, null))), TEACHER_ID));

        assertEquals(ErrorCode.QUESTION_NOT_FOUND, exception.getErrorCode());
        verify(exerciseRepository, never()).save(any());
    }

    @Test
    void rejectsEssayQuestionInMultipleChoiceExercise() {
        when(questionRepository.findAllByIdInAndCourse_IdAndDeletedAtIsNull(List.of(10L), COURSE_ID))
                .thenReturn(List.of(bankQuestion(10L, QuestionType.ESSAY, "1")));

        AppException exception = assertThrows(AppException.class, () -> service.createExercise(
                createRequest(null, List.of(new ExerciseBankQuestionRequest(10L, null))), TEACHER_ID));

        assertEquals(ErrorCode.EXERCISE_INVALID_QUESTION, exception.getErrorCode());
    }

    @Test
    void appendsBankQuestionsToEndOfDraftExercise() {
        Exercise exercise = draftWith(bankQuestion(10L, QuestionType.SINGLE_CHOICE, "2"));
        when(exerciseRepository.findForUpdate(7L, TEACHER_ID)).thenReturn(Optional.of(exercise));
        when(questionRepository.findAllByIdInAndCourse_IdAndDeletedAtIsNull(List.of(11L), COURSE_ID))
                .thenReturn(List.of(bankQuestion(11L, QuestionType.MULTIPLE_CHOICE, "3")));

        ExerciseDetailResponse response = service.addQuestions(7L,
                new AddExerciseQuestionsRequest(List.of(new ExerciseBankQuestionRequest(11L, new BigDecimal("0.5")))), TEACHER_ID);

        assertEquals(List.of("10", "11"), response.questions().stream().map(QuestionDetail::id).toList());
        assertEquals(2, response.questions().get(1).orderIndex());
        assertEquals(0, new BigDecimal("2.5").compareTo(response.maxScore()));
    }

    @Test
    void rejectsAppendToPublishedExercise() {
        Exercise exercise = draftWith(bankQuestion(10L, QuestionType.SINGLE_CHOICE, "2"));
        exercise.setStatus(ExerciseStatus.PUBLISHED);
        when(exerciseRepository.findForUpdate(7L, TEACHER_ID)).thenReturn(Optional.of(exercise));

        AppException exception = assertThrows(AppException.class, () -> service.addQuestions(7L,
                new AddExerciseQuestionsRequest(List.of(new ExerciseBankQuestionRequest(11L, null))), TEACHER_ID));

        assertEquals(ErrorCode.EXERCISE_NOT_EDITABLE, exception.getErrorCode());
        verify(questionRepository, never()).findAllByIdInAndCourse_IdAndDeletedAtIsNull(anyList(), eq(COURSE_ID));
    }

    @Test
    void rejectsQuestionAlreadyInExercise() {
        Exercise exercise = draftWith(bankQuestion(10L, QuestionType.SINGLE_CHOICE, "2"));
        when(exerciseRepository.findForUpdate(7L, TEACHER_ID)).thenReturn(Optional.of(exercise));

        AppException exception = assertThrows(AppException.class, () -> service.addQuestions(7L,
                new AddExerciseQuestionsRequest(List.of(new ExerciseBankQuestionRequest(10L, null))), TEACHER_ID));

        assertEquals(ErrorCode.EXERCISE_INVALID_QUESTION, exception.getErrorCode());
    }

    @Test
    void rejectsAppendBeyondOneHundredQuestions() {
        Exercise exercise = draftWith();
        for (long id = 1; id <= 100; id++) {
            exercise.getExerciseQuestions().add(ExerciseQuestion.builder().exercise(exercise)
                    .question(bankQuestion(id, QuestionType.SINGLE_CHOICE, "1")).orderIndex((int) id).score(BigDecimal.ONE).build());
        }
        when(exerciseRepository.findForUpdate(7L, TEACHER_ID)).thenReturn(Optional.of(exercise));

        AppException exception = assertThrows(AppException.class, () -> service.addQuestions(7L,
                new AddExerciseQuestionsRequest(List.of(new ExerciseBankQuestionRequest(200L, null))), TEACHER_ID));

        assertEquals(ErrorCode.EXERCISE_INVALID_QUESTION, exception.getErrorCode());
    }

    @Test
    void returnsNotFoundWhenTeacherDoesNotOwnExercise() {
        when(exerciseRepository.findForUpdate(7L, TEACHER_ID)).thenReturn(Optional.empty());

        AppException exception = assertThrows(AppException.class, () -> service.addQuestions(7L,
                new AddExerciseQuestionsRequest(List.of(new ExerciseBankQuestionRequest(10L, null))), TEACHER_ID));

        assertEquals(ErrorCode.EXERCISE_NOT_FOUND, exception.getErrorCode());
    }

    private CreateExerciseRequest createRequest(List<QuestionRequest> manual, List<ExerciseBankQuestionRequest> bank) {
        return new CreateExerciseRequest(1L, "Đề", null, ExerciseType.MULTIPLE_CHOICE, Difficulty.EASY, 30, manual, bank);
    }

    private QuestionRequest manual(String content) {
        return new QuestionRequest(content, QuestionType.SINGLE_CHOICE, new BigDecimal("1.5"), null, null,
                List.of(new OptionRequest("Đúng", true), new OptionRequest("Sai", false)));
    }

    private Question bankQuestion(Long id, QuestionType type, String score) {
        return Question.builder().id(id).course(course).questionType(type).content("Câu " + id)
                .score(new BigDecimal(score)).difficulty(Difficulty.EASY).rubric(type == QuestionType.ESSAY ? "Đủ ý" : null)
                .build();
    }

    // Đề bản nháp chứa sẵn các câu theo thứ tự, điểm theo điểm mặc định
    private Exercise draftWith(Question... questions) {
        Exercise exercise = Exercise.builder()
                .id(7L).lesson(lesson).title("Đề").exerciseType(ExerciseType.MULTIPLE_CHOICE)
                .difficulty(Difficulty.EASY).timeLimit(30).status(ExerciseStatus.DRAFT)
                .maxScore(BigDecimal.ZERO).exerciseQuestions(new ArrayList<>())
                .build();
        for (Question question : questions) {
            exercise.getExerciseQuestions().add(ExerciseQuestion.builder().exercise(exercise).question(question)
                    .orderIndex(exercise.getExerciseQuestions().size() + 1).score(question.getScore()).build());
            exercise.setMaxScore(exercise.getMaxScore().add(question.getScore()));
        }
        return exercise;
    }
}
