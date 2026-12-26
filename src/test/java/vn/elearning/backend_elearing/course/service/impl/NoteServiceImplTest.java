package vn.elearning.backend_elearing.course.service.impl;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;
import vn.elearning.backend_elearing.course.dto.request.CreateNoteRequest;
import vn.elearning.backend_elearing.course.dto.request.UpdateNoteRequest;
import vn.elearning.backend_elearing.course.dto.response.NoteResponse;
import vn.elearning.backend_elearing.course.entity.Chapter;
import vn.elearning.backend_elearing.course.entity.Course;
import vn.elearning.backend_elearing.course.entity.Lesson;
import vn.elearning.backend_elearing.course.entity.Note;
import vn.elearning.backend_elearing.course.enums.NoteTag;
import vn.elearning.backend_elearing.course.repository.NoteRepository;
import vn.elearning.backend_elearing.course.service.LessonService;
import vn.elearning.backend_elearing.user.entity.User;
import vn.elearning.backend_elearing.user.repository.UserRepository;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class NoteServiceImplTest {
    private static final long USER_ID = 21L;

    @Mock private NoteRepository noteRepository;
    @Mock private LessonService lessonService;
    @Mock private UserRepository userRepository;
    @InjectMocks private NoteServiceImpl service;

    private final User user = User.builder().id(USER_ID).build();
    private Lesson lesson;
    private Note note;

    @BeforeEach
    void setUp() {
        Course course = Course.builder().id(13L).title("Spring Boot").build();
        lesson = Lesson.builder().id(77L).lessonName("Dependency Injection")
                .chapter(Chapter.builder().id(11L).course(course).build()).build();
        note = Note.builder().id(5L).user(user).lesson(lesson).videoTimestamp(90)
                .content("cũ").tag(NoteTag.IMPORTANT).build();
    }

    @Test
    void getMine_mapsLessonAndCourse_withoutLimitLoadsAll() {
        when(noteRepository.findMine(USER_ID, 13L, Pageable.unpaged())).thenReturn(List.of(note));

        List<NoteResponse> result = service.getMine(USER_ID, 13L, null);

        assertThat(result).singleElement().satisfies(n -> {
            assertThat(n.courseId()).isEqualTo(13L);
            assertThat(n.courseTitle()).isEqualTo("Spring Boot");
            assertThat(n.lessonId()).isEqualTo(77L);
            assertThat(n.lessonTitle()).isEqualTo("Dependency Injection");
            assertThat(n.videoTimestamp()).isEqualTo(90);
        });
    }

    @Test
    void getMine_withLimit_loadsOnlyFirstRows() {
        when(noteRepository.findMine(USER_ID, null, PageRequest.of(0, 2))).thenReturn(List.of(note));

        assertThat(service.getMine(USER_ID, null, 2)).hasSize(1);
    }

    @Test
    void create_savesForCurrentUserWithStrippedContent() {
        when(userRepository.findById(USER_ID)).thenReturn(Optional.of(user));
        when(lessonService.getViewableLesson(77L, USER_ID)).thenReturn(lesson);
        when(noteRepository.save(any())).thenAnswer(i -> i.getArgument(0));

        NoteResponse result = service.create(USER_ID, new CreateNoteRequest(77L, 120, "  nhớ kỹ \n", NoteTag.TRICKY));

        assertThat(result.content()).isEqualTo("nhớ kỹ");
        assertThat(result.tag()).isEqualTo(NoteTag.TRICKY);
        assertThat(result.videoTimestamp()).isEqualTo(120);
        verify(noteRepository).save(argThat(n -> n.getUser() == user && n.getLesson() == lesson));
    }

    @Test
    void create_lessonNotViewable_isRejectedAndNotSaved() {
        when(userRepository.findById(USER_ID)).thenReturn(Optional.of(user));
        when(lessonService.getViewableLesson(77L, USER_ID)).thenThrow(new AppException(ErrorCode.FORBIDDEN));

        assertThatThrownBy(() -> service.create(USER_ID, new CreateNoteRequest(77L, 0, "a", NoteTag.IMPORTANT)))
                .isInstanceOfSatisfying(AppException.class, e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.FORBIDDEN));
        verifyNoInteractions(noteRepository);
    }

    @Test
    void update_changesContentAndTagOnly_withoutCheckingEnrollment() {
        when(noteRepository.findMineById(5L, USER_ID)).thenReturn(Optional.of(note));
        when(noteRepository.save(note)).thenReturn(note);

        NoteResponse result = service.update(USER_ID, 5L, new UpdateNoteRequest(" mới ", NoteTag.UNDERSTOOD));

        assertThat(result.content()).isEqualTo("mới");
        assertThat(result.tag()).isEqualTo(NoteTag.UNDERSTOOD);
        assertThat(result.videoTimestamp()).isEqualTo(90);
        verifyNoInteractions(lessonService);
    }

    @Test
    void delete_removesOwnNote() {
        when(noteRepository.findMineById(5L, USER_ID)).thenReturn(Optional.of(note));

        service.delete(USER_ID, 5L);

        verify(noteRepository).delete(note);
    }

    @Test
    void updateAndDelete_noteOfAnotherUser_isNotFound() {
        when(noteRepository.findMineById(5L, 99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.update(99L, 5L, new UpdateNoteRequest("x", NoteTag.IMPORTANT)))
                .isInstanceOfSatisfying(AppException.class, e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.NOTE_NOT_FOUND));
        assertThatThrownBy(() -> service.delete(99L, 5L))
                .isInstanceOfSatisfying(AppException.class, e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.NOTE_NOT_FOUND));
        verify(noteRepository, never()).save(any());
        verify(noteRepository, never()).delete(any());
    }
}
