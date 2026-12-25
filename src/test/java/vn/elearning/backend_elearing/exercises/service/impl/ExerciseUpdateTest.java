package vn.elearning.backend_elearing.exercises.service.impl;

import vn.elearning.backend_elearing.course.repository.CourseRepository;
import vn.elearning.backend_elearing.exercises.service.ExerciseAccess;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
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
import vn.elearning.backend_elearing.exercises.dto.request.ExerciseBankQuestionRequest;
import vn.elearning.backend_elearing.exercises.dto.request.OptionRequest;
import vn.elearning.backend_elearing.exercises.dto.request.QuestionRequest;
import vn.elearning.backend_elearing.exercises.dto.request.UpdateExerciseQuestionRequest;
import vn.elearning.backend_elearing.exercises.dto.request.UpdateExerciseRequest;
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
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

// Sửa nội dung đề bản nháp
@ExtendWith(MockitoExtension.class)
class ExerciseUpdateTest {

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
    void updatesGeneralInfoAndOnlyLinkWhenScoreAndOrderChange() {
        Question first = choice(10L);
        Question second = choice(11L);
        givenDraft(first, second);

        ExerciseDetailResponse response = service.updateExercise(7L, new UpdateExerciseRequest(1L, "  Tên mới ", " ",
                ExerciseType.MULTIPLE_CHOICE, Difficulty.HARD, 45,
                List.of(item(11L, sameAs(11L, "3")), item(10L, sameAs(10L, "4"))), null), TEACHER_ID);

        assertEquals("Tên mới", response.title());
        assertNull(response.description());
        assertEquals(Difficulty.HARD, response.difficulty());
        assertEquals(45, response.timeLimit());
        assertEquals(List.of("11", "10"), ids(response));
        assertEquals(List.of(1, 2), response.questions().stream().map(QuestionDetail::orderIndex).toList());
        assertEquals(0, new BigDecimal("7").compareTo(response.maxScore()));
        // Điểm mặc định của câu trong ngân hàng không đổi, không câu nào được tạo thêm
        assertEquals(new BigDecimal("2"), first.getScore());
        verify(questionRepository, never()).saveAll(anyList());
    }

    @Test
    void rewritesQuestionInPlaceWhenOnlyThisExerciseUsesIt() {
        Question question = choice(10L);
        question.setTag("OOP");
        givenDraft(question);

        ExerciseDetailResponse response = service.updateExercise(7L, update(List.of(item(10L, manual("Nội dung mới")))), TEACHER_ID);

        assertEquals(List.of("10"), ids(response));
        assertEquals("Nội dung mới", question.getContent());
        assertEquals(2, question.getOptions().size());
        assertEquals("OOP", question.getTag());
        assertEquals(new BigDecimal("2"), question.getScore());
        assertEquals(new BigDecimal("1.5"), response.questions().get(0).score());
        verify(questionRepository, never()).saveAll(anyList());
    }

    @Test
    void createsNewQuestionWhenAnotherExerciseSharesIt() {
        Question shared = choice(10L);
        givenDraft(shared);
        givenUsage(10L, 2L);

        ExerciseDetailResponse response = service.updateExercise(7L, update(List.of(item(10L, manual("Nội dung mới")))), TEACHER_ID);

        assertEquals(List.of("500"), ids(response));
        assertEquals("Câu 10", shared.getContent());
        assertEquals("Nội dung mới", response.questions().get(0).content());
    }

    @Test
    void createsNewQuestionWhenFormatChanges() {
        Question choice = choice(10L);
        givenDraft(choice);
        QuestionRequest essay = new QuestionRequest("Trình bày", QuestionType.ESSAY, BigDecimal.TEN, null, "Đủ ý", null);

        ExerciseDetailResponse response = service.updateExercise(7L, new UpdateExerciseRequest(1L, "Đề", null,
                ExerciseType.ESSAY, Difficulty.EASY, 30, List.of(item(10L, essay)), null), TEACHER_ID);

        assertEquals(List.of("500"), ids(response));
        assertEquals(ExerciseType.ESSAY, response.exerciseType());
        assertEquals(QuestionType.SINGLE_CHOICE, choice.getQuestionType());
    }

    @Test
    void addsNewAndBankQuestionsAndRemovesMissingOnes() {
        Exercise exercise = givenDraft(choice(10L), choice(11L));
        Question bankQuestion = choice(20L);
        when(questionRepository.findAllByIdInAndCourse_IdAndDeletedAtIsNull(List.of(20L), COURSE_ID))
                .thenReturn(List.of(bankQuestion));

        ExerciseDetailResponse response = service.updateExercise(7L, new UpdateExerciseRequest(1L, "Đề", null,
                ExerciseType.MULTIPLE_CHOICE, Difficulty.EASY, 30,
                List.of(item(null, manual("Câu mới")), item(11L, sameAs(11L, "2"))),
                List.of(new ExerciseBankQuestionRequest(20L, null))), TEACHER_ID);

        assertEquals(List.of("500", "11", "20"), ids(response));
        assertEquals(List.of(1, 2, 3), response.questions().stream().map(QuestionDetail::orderIndex).toList());
        assertEquals(0, new BigDecimal("5.5").compareTo(response.maxScore()));
        assertEquals(3, exercise.getExerciseQuestions().size());
    }

    @Test
    void movesToAnotherLessonOfSameCourseOnly() {
        Exercise exercise = givenDraft(choice(10L));
        Lesson sameCourse = Lesson.builder().id(2L).chapter(lesson.getChapter()).build();
        Course other = Course.builder().id(99L).teacher(course.getTeacher()).build();
        Lesson otherCourse = Lesson.builder().id(3L).chapter(Chapter.builder().id(8L).course(other).build()).build();
        when(lessonRepository.findWithCourseById(2L)).thenReturn(Optional.of(sameCourse));
        when(lessonRepository.findWithCourseById(3L)).thenReturn(Optional.of(otherCourse));

        assertError(ErrorCode.QUESTION_LESSON_NOT_IN_COURSE, updateLesson(3L));
        service.updateExercise(7L, updateLesson(2L), TEACHER_ID);

        assertSame(sameCourse, exercise.getLesson());
    }

    @ParameterizedTest
    @EnumSource(value = ExerciseStatus.class, names = {"PUBLISHED", "ARCHIVED"})
    void rejectsExerciseThatIsNotDraft(ExerciseStatus status) {
        givenDraft(choice(10L)).setStatus(status);

        assertError(ErrorCode.EXERCISE_NOT_EDITABLE, update(List.of(item(10L, manual("Mới")))));
    }

    @Test
    void rejectsInvalidQuestionLists() {
        givenDraft(choice(10L));

        assertError(ErrorCode.EXERCISE_INVALID_QUESTION, update(List.of()));
        assertError(ErrorCode.EXERCISE_INVALID_QUESTION, update(List.of(item(10L, manual("A")), item(10L, manual("B")))));
        assertError(ErrorCode.QUESTION_NOT_FOUND, update(List.of(item(77L, manual("Câu của đề khác")))));
        // Câu ngân hàng trùng câu đang giữ trong đề
        assertError(ErrorCode.EXERCISE_INVALID_QUESTION, new UpdateExerciseRequest(1L, "Đề", null,
                ExerciseType.MULTIPLE_CHOICE, Difficulty.EASY, 30, List.of(item(10L, sameAs(10L, "2"))),
                List.of(new ExerciseBankQuestionRequest(10L, null))));
    }

    @Test
    void returnsNotFoundWhenTeacherDoesNotOwnExercise() {
        when(exerciseRepository.findForUpdate(7L, TEACHER_ID)).thenReturn(Optional.empty());

        assertError(ErrorCode.EXERCISE_NOT_FOUND, update(List.of(item(null, manual("Mới")))));
    }

    private void assertError(ErrorCode expected, UpdateExerciseRequest request) {
        AppException exception = assertThrows(AppException.class, () -> service.updateExercise(7L, request, TEACHER_ID));
        assertEquals(expected, exception.getErrorCode());
        verify(exerciseRepository, never()).save(any());
    }

    private List<String> ids(ExerciseDetailResponse response) {
        return response.questions().stream().map(QuestionDetail::id).toList();
    }

    private UpdateExerciseRequest update(List<UpdateExerciseQuestionRequest> items) {
        return new UpdateExerciseRequest(1L, "Đề", null, ExerciseType.MULTIPLE_CHOICE, Difficulty.EASY, 30, items, null);
    }

    private UpdateExerciseRequest updateLesson(Long lessonId) {
        return new UpdateExerciseRequest(lessonId, "Đề", null, ExerciseType.MULTIPLE_CHOICE, Difficulty.EASY, 30,
                List.of(item(10L, sameAs(10L, "2"))), null);
    }

    private UpdateExerciseQuestionRequest item(Long id, QuestionRequest question) {
        return new UpdateExerciseQuestionRequest(id, question);
    }

    // Đúng nội dung câu do choice(id) tạo, chỉ khác điểm
    private QuestionRequest sameAs(Long id, String score) {
        return new QuestionRequest("Câu " + id, QuestionType.SINGLE_CHOICE, new BigDecimal(score), null, null,
                List.of(new OptionRequest("A", true), new OptionRequest("B", false)));
    }

    private Question choice(Long id) {
        Question question = questionMapper.toEntity(sameAs(id, "2"), course, course.getTeacher(), Difficulty.EASY, null);
        question.setId(id);
        return question;
    }

    private Exercise givenDraft(Question... questions) {
        Exercise exercise = draftWith(questions);
        when(exerciseRepository.findForUpdate(7L, TEACHER_ID)).thenReturn(Optional.of(exercise));
        return exercise;
    }

    private void givenUsage(Long questionId, Long count) {
        QuestionRepository.ExerciseCount row = mock(QuestionRepository.ExerciseCount.class);
        when(row.getQuestionId()).thenReturn(questionId);
        when(row.getExerciseCount()).thenReturn(count);
        when(questionRepository.countExercisesByQuestionIds(List.of(questionId))).thenReturn(List.of(row));
    }

    private QuestionRequest manual(String content) {
        return new QuestionRequest(content, QuestionType.SINGLE_CHOICE, new BigDecimal("1.5"), null, null,
                List.of(new OptionRequest("Đúng", true), new OptionRequest("Sai", false)));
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
