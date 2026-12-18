package vn.elearning.backend_elearing.exercises.service.impl;

import java.util.Map;
import vn.elearning.backend_elearing.exercises.enums.CodeLanguage;
import vn.elearning.backend_elearing.exercises.dto.request.TestCaseRequest;
import vn.elearning.backend_elearing.exercises.dto.request.CodeQuestionRequest;
import vn.elearning.backend_elearing.exercises.service.ExerciseAccess;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;
import vn.elearning.backend_elearing.course.entity.Chapter;
import vn.elearning.backend_elearing.course.entity.Course;
import vn.elearning.backend_elearing.course.entity.Lesson;
import vn.elearning.backend_elearing.course.repository.LessonRepository;
import vn.elearning.backend_elearing.exercises.dto.response.QuestionCountsResponse;
import vn.elearning.backend_elearing.course.repository.CourseRepository;
import vn.elearning.backend_elearing.exercises.dto.request.CreateBankQuestionRequest;
import vn.elearning.backend_elearing.exercises.dto.request.OptionRequest;
import vn.elearning.backend_elearing.exercises.dto.request.QuestionRequest;
import vn.elearning.backend_elearing.exercises.dto.request.UpdateBankQuestionRequest;
import vn.elearning.backend_elearing.exercises.dto.response.BankQuestionResponse;
import vn.elearning.backend_elearing.exercises.dto.response.QuestionImportError;
import vn.elearning.backend_elearing.exercises.dto.response.QuestionImportResponse;
import vn.elearning.backend_elearing.exercises.excel.ImportedQuestion;
import vn.elearning.backend_elearing.exercises.enums.QuestionImportType;
import vn.elearning.backend_elearing.exercises.excel.QuestionExcelReader;
import vn.elearning.backend_elearing.exercises.excel.QuestionExcelTemplate;
import org.springframework.mock.web.MockMultipartFile;
import vn.elearning.backend_elearing.exercises.entity.Option;
import vn.elearning.backend_elearing.exercises.entity.Question;
import vn.elearning.backend_elearing.exercises.enums.Difficulty;
import vn.elearning.backend_elearing.exercises.enums.ExerciseStatus;
import vn.elearning.backend_elearing.exercises.enums.QuestionType;
import vn.elearning.backend_elearing.exercises.repository.QuestionRepository;
import vn.elearning.backend_elearing.exercises.service.QuestionRules;
import vn.elearning.backend_elearing.exercises.mapper.QuestionMapper;
import vn.elearning.backend_elearing.user.entity.User;
import vn.elearning.backend_elearing.user.enums.UserRole;
import vn.elearning.backend_elearing.user.repository.UserRepository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.isNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class QuestionBankServiceImplTest {

    private static final Long TEACHER_ID = 5L;

    @Mock
    private QuestionRepository questionRepository;
    @Spy
    private QuestionRules questionRules = new QuestionRules();
    @Spy
    private QuestionMapper questionMapper = new QuestionMapper();
    @Mock
    private LessonRepository lessonRepository;
    @Mock
    private QuestionExcelReader questionExcelReader;
    @Mock
    private QuestionExcelTemplate questionExcelTemplate;
    private final UserRepository userRepository = mock(UserRepository.class);
    private final CourseRepository courseRepository = mock(CourseRepository.class);
    @Spy
    private ExerciseAccess exerciseAccess = new ExerciseAccess(userRepository, courseRepository);
    @InjectMocks
    private QuestionBankServiceImpl service;

    private User teacher;
    private Course course;

    @BeforeEach
    void setUp() {
        teacher = User.builder().id(TEACHER_ID).role(UserRole.TEACHER).build();
        course = Course.builder().id(3L).title("Java").teacher(teacher).build();
        lenient().when(userRepository.findById(TEACHER_ID)).thenReturn(Optional.of(teacher));
        lenient().when(questionRepository.save(any(Question.class))).thenAnswer(invocation -> {
            Question question = invocation.getArgument(0);
            question.setId(100L);
            return question;
        });
        lenient().when(questionRepository.saveAndFlush(any(Question.class))).thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Test
    void createsQuestionInOwnCourse() {
        when(courseRepository.findById(3L)).thenReturn(Optional.of(course));

        BankQuestionResponse response = service.createQuestion(
                new CreateBankQuestionRequest(3L, null, Difficulty.MEDIUM, "  OOP  ", singleChoice("2 + 2 = ?")), TEACHER_ID);

        ArgumentCaptor<Question> saved = ArgumentCaptor.forClass(Question.class);
        verify(questionRepository).save(saved.capture());
        assertEquals(course, saved.getValue().getCourse());
        assertEquals(teacher, saved.getValue().getCreatedBy());
        assertEquals("OOP", saved.getValue().getTag());
        assertEquals(2, saved.getValue().getOptions().size());
        assertEquals("100", response.id());
        assertEquals(Difficulty.MEDIUM, response.difficulty());
    }

    @Test
    void rejectsCourseOfAnotherTeacher() {
        User other = User.builder().id(9L).build();
        when(courseRepository.findById(3L)).thenReturn(Optional.of(Course.builder().id(3L).teacher(other).build()));

        AppException exception = assertThrows(AppException.class, () -> service.createQuestion(
                new CreateBankQuestionRequest(3L, null, Difficulty.EASY, null, singleChoice("x")), TEACHER_ID));

        assertEquals(ErrorCode.COURSE_NOT_FOUND, exception.getErrorCode());
        verify(questionRepository, never()).save(any());
    }

    @Test
    void rejectsStudent() {
        when(userRepository.findById(7L)).thenReturn(Optional.of(User.builder().id(7L).role(UserRole.STUDENT).build()));

        AppException exception = assertThrows(AppException.class, () -> service.createQuestion(
                new CreateBankQuestionRequest(3L, null, Difficulty.EASY, null, singleChoice("x")), 7L));

        assertEquals(ErrorCode.FORBIDDEN, exception.getErrorCode());
    }

    @Test
    void rejectsInvalidQuestion() {
        when(courseRepository.findById(3L)).thenReturn(Optional.of(course));
        QuestionRequest twoAnswers = new QuestionRequest("x", QuestionType.SINGLE_CHOICE, BigDecimal.ONE, null, null,
                List.of(new OptionRequest("A", true), new OptionRequest("B", true)));

        AppException exception = assertThrows(AppException.class, () -> service.createQuestion(
                new CreateBankQuestionRequest(3L, null, Difficulty.EASY, null, twoAnswers), TEACHER_ID));

        assertEquals(ErrorCode.EXERCISE_INVALID_QUESTION, exception.getErrorCode());
    }

    @Test
    void returnsNotFoundForQuestionOutsideOwnCourses() {
        when(questionRepository.findByIdAndCourse_Teacher_IdAndDeletedAtIsNull(100L, TEACHER_ID)).thenReturn(Optional.empty());

        AppException exception = assertThrows(AppException.class, () -> service.getQuestion(100L, TEACHER_ID));

        assertEquals(ErrorCode.QUESTION_NOT_FOUND, exception.getErrorCode());
    }

    private static QuestionRequest codeQuestion(String expected) {
        CodeQuestionRequest code = new CodeQuestionRequest(List.of(CodeLanguage.PYTHON, CodeLanguage.CPP),
                Map.of(CodeLanguage.PYTHON, "n = int(input())\n", CodeLanguage.CPP, "  "),
                CodeLanguage.PYTHON, "print(int(input()) * 2)", null, null,
                List.of(new TestCaseRequest(null, expected, true), new TestCaseRequest("5", "10", false)));
        return new QuestionRequest("Nhân đôi", QuestionType.CODE, BigDecimal.TEN, null, null, null, code);
    }

    @Test
    void createsCodeQuestionWithConfigAndTestCases() {
        when(courseRepository.findById(3L)).thenReturn(Optional.of(course));

        BankQuestionResponse response = service.createQuestion(
                new CreateBankQuestionRequest(3L, null, Difficulty.EASY, null, codeQuestion("0")), TEACHER_ID);

        ArgumentCaptor<Question> saved = ArgumentCaptor.forClass(Question.class);
        verify(questionRepository).save(saved.capture());
        Question question = saved.getValue();
        assertEquals(2000, question.getCodeConfig().timeLimitMs());
        assertEquals(Map.of(CodeLanguage.PYTHON, "n = int(input())\n"), question.getCodeConfig().starterCode());
        assertEquals(2, question.getTestCases().size());
        assertEquals("", question.getTestCases().get(0).getInput());
        assertEquals(question, question.getTestCases().get(1).getQuestion());
        assertEquals(2, question.getTestCases().get(1).getOrderIndex());
        assertEquals(null, response.options());
        assertEquals("print(int(input()) * 2)", response.code().solutionCode());
        assertEquals(2, response.code().testCases().size());
    }

    @Test
    void updatesCodeQuestionAndReplacesTestCases() {
        Question question = existingQuestion();
        question.setQuestionType(QuestionType.CODE);
        question.getOptions().clear();
        when(questionRepository.findByIdAndCourse_Teacher_IdAndDeletedAtIsNull(100L, TEACHER_ID)).thenReturn(Optional.of(question));
        when(questionRepository.existsInExerciseWithStatus(100L, ExerciseStatus.PUBLISHED)).thenReturn(false);
        service.updateQuestion(100L, new UpdateBankQuestionRequest(null, Difficulty.HARD, null, codeQuestion("0")), TEACHER_ID);

        BankQuestionResponse response = service.updateQuestion(100L,
                new UpdateBankQuestionRequest(null, Difficulty.HARD, null, codeQuestion("1")), TEACHER_ID);

        assertEquals(2, question.getTestCases().size());
        assertEquals("1", response.code().testCases().get(0).expectedOutput());
    }

    @Test
    void updatesQuestionAndReplacesOptions() {
        Question question = existingQuestion();
        when(questionRepository.findByIdAndCourse_Teacher_IdAndDeletedAtIsNull(100L, TEACHER_ID)).thenReturn(Optional.of(question));
        when(questionRepository.existsInExerciseWithStatus(100L, ExerciseStatus.PUBLISHED)).thenReturn(false);

        BankQuestionResponse response = service.updateQuestion(100L,
                new UpdateBankQuestionRequest(null, Difficulty.HARD, null, singleChoice("3 + 3 = ?")), TEACHER_ID);

        assertEquals("3 + 3 = ?", response.content());
        assertEquals(Difficulty.HARD, response.difficulty());
        assertEquals(2, question.getOptions().size());
        assertEquals(question, question.getOptions().get(0).getQuestion());
        verify(questionRepository).flush();
    }

    @Test
    void blocksUpdateWhenQuestionIsInPublishedExercise() {
        when(questionRepository.findByIdAndCourse_Teacher_IdAndDeletedAtIsNull(100L, TEACHER_ID))
                .thenReturn(Optional.of(existingQuestion()));
        when(questionRepository.existsInExerciseWithStatus(100L, ExerciseStatus.PUBLISHED)).thenReturn(true);

        AppException exception = assertThrows(AppException.class, () -> service.updateQuestion(100L,
                new UpdateBankQuestionRequest(null, Difficulty.EASY, null, singleChoice("y")), TEACHER_ID));

        assertEquals(ErrorCode.QUESTION_IN_USE, exception.getErrorCode());
        verify(questionRepository, never()).saveAndFlush(any());
    }

    @Test
    void blocksTypeChangeWhenQuestionIsInAnyExercise() {
        when(questionRepository.findByIdAndCourse_Teacher_IdAndDeletedAtIsNull(100L, TEACHER_ID))
                .thenReturn(Optional.of(existingQuestion()));
        when(questionRepository.existsInExerciseWithStatus(100L, ExerciseStatus.PUBLISHED)).thenReturn(false);
        when(questionRepository.existsInAnyExercise(100L)).thenReturn(true);
        QuestionRequest essay = new QuestionRequest("Giải thích", QuestionType.ESSAY, BigDecimal.ONE, null, "Đủ ý", null);

        AppException exception = assertThrows(AppException.class, () -> service.updateQuestion(100L,
                new UpdateBankQuestionRequest(null, Difficulty.EASY, null, essay), TEACHER_ID));

        assertEquals(ErrorCode.QUESTION_IN_USE, exception.getErrorCode());
    }

    @Test
    void softDeletesQuestion() {
        Question question = existingQuestion();
        when(questionRepository.findByIdAndCourse_Teacher_IdAndDeletedAtIsNull(100L, TEACHER_ID)).thenReturn(Optional.of(question));

        service.deleteQuestion(100L, TEACHER_ID);

        assertNotNull(question.getDeletedAt());
        verify(questionRepository).save(question);
    }

    @Test
    void escapesKeywordForLikeQuery() {
        when(questionRepository.search(eq(TEACHER_ID), any(), any(), any(), anyBoolean(), any(), any(), any(), any(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of()));

        service.getQuestions(TEACHER_ID, null, null, null, false, null, null, null, " 50%_Off! ", 1, 10, "createdAt", "desc");

        verify(questionRepository).search(eq(TEACHER_ID), any(), any(), any(), anyBoolean(), any(), any(), any(),
                eq("%50!%!_off!!%"), any(Pageable.class));
    }

    @Test
    void rejectsUnknownSortField() {
        AppException exception = assertThrows(AppException.class, () ->
                service.getQuestions(TEACHER_ID, null, null, null, false, null, null, null, null, 1, 10, "content", "desc"));

        assertEquals(ErrorCode.INVALID_REQUEST, exception.getErrorCode());
        verify(questionRepository, never()).search(anyLong(), any(), any(), any(), anyBoolean(), any(), any(), any(), any(), any());
    }

    @Test
    void importsAllRowsIntoOwnCourse() {
        when(courseRepository.findById(3L)).thenReturn(Optional.of(course));
        MockMultipartFile file = new MockMultipartFile("file", "a.xlsx", null, new byte[]{1});
        when(questionExcelReader.read(file, QuestionImportType.CHOICE)).thenReturn(List.of(
                new ImportedQuestion(2, singleChoice("Câu 1"), Difficulty.EASY, "OOP"),
                new ImportedQuestion(3, singleChoice("Câu 2"), Difficulty.HARD, null)));
        when(questionRepository.saveAll(any())).thenAnswer(invocation -> {
            List<Question> questions = invocation.getArgument(0);
            for (int i = 0; i < questions.size(); i++) {
                questions.get(i).setId(200L + i);
            }
            return questions;
        });

        QuestionImportResponse response = service.importQuestions(3L, null, QuestionImportType.CHOICE, file, TEACHER_ID);

        assertEquals(2, response.importedCount());
        assertEquals(List.of("200", "201"), response.questionIds());
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<Question>> saved = ArgumentCaptor.forClass(List.class);
        verify(questionRepository).saveAll(saved.capture());
        assertEquals(course, saved.getValue().get(0).getCourse());
        assertEquals("OOP", saved.getValue().get(0).getTag());
        assertEquals(Difficulty.HARD, saved.getValue().get(1).getDifficulty());
    }

    @Test
    void importSavesNothingWhenFileHasErrors() {
        when(courseRepository.findById(3L)).thenReturn(Optional.of(course));
        MockMultipartFile file = new MockMultipartFile("file", "a.xlsx", null, new byte[]{1});
        when(questionExcelReader.read(file, QuestionImportType.CHOICE)).thenThrow(new AppException(ErrorCode.QUESTION_IMPORT_INVALID,
                List.of(new QuestionImportError(5, "Đáp án đúng", "Chưa nhập đáp án đúng"))));

        AppException exception = assertThrows(AppException.class, () -> service.importQuestions(3L, null, QuestionImportType.CHOICE, file, TEACHER_ID));

        assertEquals(ErrorCode.QUESTION_IMPORT_INVALID, exception.getErrorCode());
        verify(questionRepository, never()).saveAll(any());
    }

    @Test
    void importRejectsCourseOfAnotherTeacherBeforeReadingFile() {
        when(courseRepository.findById(3L)).thenReturn(Optional.of(Course.builder().id(3L).teacher(User.builder().id(9L).build()).build()));
        MockMultipartFile file = new MockMultipartFile("file", "a.xlsx", null, new byte[]{1});

        AppException exception = assertThrows(AppException.class, () -> service.importQuestions(3L, null, QuestionImportType.CHOICE, file, TEACHER_ID));

        assertEquals(ErrorCode.COURSE_NOT_FOUND, exception.getErrorCode());
        verify(questionExcelReader, never()).read(any(), any());
    }

    // ---------- Gắn câu với bài học ----------

    @Test
    void createsQuestionInLessonOfCourse() {
        when(courseRepository.findById(3L)).thenReturn(Optional.of(course));
        Lesson lesson = lessonOf(course, 40L);
        when(lessonRepository.findWithCourseById(40L)).thenReturn(Optional.of(lesson));

        BankQuestionResponse response = service.createQuestion(
                new CreateBankQuestionRequest(3L, 40L, Difficulty.EASY, null, singleChoice("x")), TEACHER_ID);

        ArgumentCaptor<Question> saved = ArgumentCaptor.forClass(Question.class);
        verify(questionRepository).save(saved.capture());
        assertEquals(lesson, saved.getValue().getLesson());
        assertEquals("40", response.lessonId());
        assertEquals("20", response.chapterId());
        assertEquals("Bài 40", response.lessonTitle());
    }

    @Test
    void rejectsLessonOfAnotherCourse() {
        when(courseRepository.findById(3L)).thenReturn(Optional.of(course));
        Course otherCourse = Course.builder().id(4L).teacher(teacher).build();
        when(lessonRepository.findWithCourseById(41L)).thenReturn(Optional.of(lessonOf(otherCourse, 41L)));

        AppException exception = assertThrows(AppException.class, () -> service.createQuestion(
                new CreateBankQuestionRequest(3L, 41L, Difficulty.EASY, null, singleChoice("x")), TEACHER_ID));

        assertEquals(ErrorCode.QUESTION_LESSON_NOT_IN_COURSE, exception.getErrorCode());
        verify(questionRepository, never()).save(any());
    }

    @Test
    void rejectsMissingLesson() {
        when(courseRepository.findById(3L)).thenReturn(Optional.of(course));
        when(lessonRepository.findWithCourseById(99L)).thenReturn(Optional.empty());

        AppException exception = assertThrows(AppException.class, () -> service.createQuestion(
                new CreateBankQuestionRequest(3L, 99L, Difficulty.EASY, null, singleChoice("x")), TEACHER_ID));

        assertEquals(ErrorCode.QUESTION_LESSON_NOT_IN_COURSE, exception.getErrorCode());
    }

    @Test
    void updateMovesQuestionToAnotherLessonOfSameCourse() {
        Question question = existingQuestion();
        question.setLesson(lessonOf(course, 40L));
        Lesson target = lessonOf(course, 42L);
        when(questionRepository.findByIdAndCourse_Teacher_IdAndDeletedAtIsNull(100L, TEACHER_ID)).thenReturn(Optional.of(question));
        when(lessonRepository.findWithCourseById(42L)).thenReturn(Optional.of(target));

        BankQuestionResponse response = service.updateQuestion(100L,
                new UpdateBankQuestionRequest(42L, Difficulty.EASY, null, singleChoice("y")), TEACHER_ID);

        assertEquals(target, question.getLesson());
        assertEquals("42", response.lessonId());
    }

    @Test
    void updateWithoutLessonUnassignsQuestion() {
        Question question = existingQuestion();
        question.setLesson(lessonOf(course, 40L));
        when(questionRepository.findByIdAndCourse_Teacher_IdAndDeletedAtIsNull(100L, TEACHER_ID)).thenReturn(Optional.of(question));

        BankQuestionResponse response = service.updateQuestion(100L,
                new UpdateBankQuestionRequest(null, Difficulty.EASY, null, singleChoice("y")), TEACHER_ID);

        assertNull(question.getLesson());
        assertNull(response.lessonId());
    }

    @Test
    void updateRejectsLessonOfAnotherCourse() {
        Question question = existingQuestion();
        when(questionRepository.findByIdAndCourse_Teacher_IdAndDeletedAtIsNull(100L, TEACHER_ID)).thenReturn(Optional.of(question));
        Course otherCourse = Course.builder().id(4L).teacher(teacher).build();
        when(lessonRepository.findWithCourseById(41L)).thenReturn(Optional.of(lessonOf(otherCourse, 41L)));

        AppException exception = assertThrows(AppException.class, () -> service.updateQuestion(100L,
                new UpdateBankQuestionRequest(41L, Difficulty.EASY, null, singleChoice("y")), TEACHER_ID));

        assertEquals(ErrorCode.QUESTION_LESSON_NOT_IN_COURSE, exception.getErrorCode());
        verify(questionRepository, never()).saveAndFlush(any());
    }

    @Test
    void passesChapterAndLessonFiltersToSearch() {
        when(questionRepository.search(eq(TEACHER_ID), any(), any(), any(), anyBoolean(), any(), any(), any(), any(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of()));

        service.getQuestions(TEACHER_ID, 3L, 20L, 40L, false, null, null, null, null, 1, 10, "createdAt", "desc");

        verify(questionRepository).search(eq(TEACHER_ID), eq(3L), eq(20L), eq(40L), eq(false), any(), any(), any(),
                eq("%"), any(Pageable.class));
    }

    @Test
    void unassignedFilterDropsChapterAndLessonFilters() {
        when(questionRepository.search(eq(TEACHER_ID), any(), any(), any(), anyBoolean(), any(), any(), any(), any(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of()));

        service.getQuestions(TEACHER_ID, 3L, 20L, 40L, true, null, null, null, null, 1, 10, "createdAt", "desc");

        verify(questionRepository).search(eq(TEACHER_ID), eq(3L), isNull(), isNull(), eq(true), any(), any(), any(),
                eq("%"), any(Pageable.class));
    }

    @Test
    void summaryCarriesLessonAndChapter() {
        Question question = existingQuestion();
        question.setLesson(lessonOf(course, 40L));
        when(questionRepository.search(eq(TEACHER_ID), any(), any(), any(), anyBoolean(), any(), any(), any(), any(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(question)));

        var page = service.getQuestions(TEACHER_ID, 3L, null, null, false, null, null, null, null, 1, 10, "createdAt", "desc");

        assertEquals("40", page.content().get(0).lessonId());
        assertEquals("20", page.content().get(0).chapterId());
        assertEquals("Bài 40", page.content().get(0).lessonTitle());
    }

    @Test
    void countsQuestionsByLessonAndUnassigned() {
        when(courseRepository.findById(3L)).thenReturn(Optional.of(course));
        when(questionRepository.countByLessonOfCourse(3L)).thenReturn(List.of(
                lessonCount(40L, 5), lessonCount(null, 2), lessonCount(42L, 1)));

        QuestionCountsResponse response = service.countQuestions(3L, TEACHER_ID);

        assertEquals(8, response.total());
        assertEquals(2, response.unassigned());
        assertEquals(List.of(new QuestionCountsResponse.LessonCount("40", 5), new QuestionCountsResponse.LessonCount("42", 1)),
                response.lessons());
    }

    @Test
    void countsRejectCourseOfAnotherTeacher() {
        when(courseRepository.findById(3L)).thenReturn(Optional.of(Course.builder().id(3L).teacher(User.builder().id(9L).build()).build()));

        AppException exception = assertThrows(AppException.class, () -> service.countQuestions(3L, TEACHER_ID));

        assertEquals(ErrorCode.COURSE_NOT_FOUND, exception.getErrorCode());
        verify(questionRepository, never()).countByLessonOfCourse(any());
    }

    @Test
    void importAttachesEveryRowToLesson() {
        when(courseRepository.findById(3L)).thenReturn(Optional.of(course));
        Lesson lesson = lessonOf(course, 40L);
        when(lessonRepository.findWithCourseById(40L)).thenReturn(Optional.of(lesson));
        MockMultipartFile file = new MockMultipartFile("file", "a.xlsx", null, new byte[]{1});
        when(questionExcelReader.read(file, QuestionImportType.CHOICE)).thenReturn(List.of(
                new ImportedQuestion(2, singleChoice("Câu 1"), Difficulty.EASY, null),
                new ImportedQuestion(3, singleChoice("Câu 2"), Difficulty.EASY, null)));
        when(questionRepository.saveAll(any())).thenAnswer(invocation -> invocation.getArgument(0));

        service.importQuestions(3L, 40L, QuestionImportType.CHOICE, file, TEACHER_ID);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<Question>> saved = ArgumentCaptor.forClass(List.class);
        verify(questionRepository).saveAll(saved.capture());
        assertEquals(lesson, saved.getValue().get(0).getLesson());
        assertEquals(lesson, saved.getValue().get(1).getLesson());
    }

    @Test
    void importRejectsLessonOfAnotherCourseBeforeReadingFile() {
        when(courseRepository.findById(3L)).thenReturn(Optional.of(course));
        Course otherCourse = Course.builder().id(4L).teacher(teacher).build();
        when(lessonRepository.findWithCourseById(41L)).thenReturn(Optional.of(lessonOf(otherCourse, 41L)));
        MockMultipartFile file = new MockMultipartFile("file", "a.xlsx", null, new byte[]{1});

        AppException exception = assertThrows(AppException.class, () -> service.importQuestions(3L, 41L, QuestionImportType.CHOICE, file, TEACHER_ID));

        assertEquals(ErrorCode.QUESTION_LESSON_NOT_IN_COURSE, exception.getErrorCode());
        verify(questionExcelReader, never()).read(any(), any());
    }

    private static Lesson lessonOf(Course course, Long lessonId) {
        Chapter chapter = Chapter.builder().id(20L).course(course).chapterName("Chương").build();
        return Lesson.builder().id(lessonId).chapter(chapter).lessonName("Bài " + lessonId).build();
    }

    private static QuestionRepository.LessonQuestionCount lessonCount(Long lessonId, long count) {
        return new QuestionRepository.LessonQuestionCount() {
            @Override
            public Long getLessonId() {
                return lessonId;
            }

            @Override
            public Long getQuestionCount() {
                return count;
            }
        };
    }

    private QuestionRequest singleChoice(String content) {
        return new QuestionRequest(content, QuestionType.SINGLE_CHOICE, new BigDecimal("1.5"), "Giải thích", null,
                List.of(new OptionRequest("Đúng", true), new OptionRequest("Sai", false)));
    }

    private Question existingQuestion() {
        Question question = Question.builder()
                .id(100L).course(course).createdBy(teacher).questionType(QuestionType.SINGLE_CHOICE)
                .content("2 + 2 = ?").score(BigDecimal.ONE).difficulty(Difficulty.EASY).build();
        question.getOptions().add(Option.builder().id(1L).question(question).orderIndex(1).content("4").isCorrect(true).build());
        question.getOptions().add(Option.builder().id(2L).question(question).orderIndex(2).content("5").isCorrect(false).build());
        return question;
    }
}
