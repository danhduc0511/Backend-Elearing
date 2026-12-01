package vn.elearning.backend_elearing.document.service.impl;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;
import vn.elearning.backend_elearing.comon.dto.FileResponse;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;
import vn.elearning.backend_elearing.comon.service.FileService;
import vn.elearning.backend_elearing.course.entity.Chapter;
import vn.elearning.backend_elearing.course.entity.Course;
import vn.elearning.backend_elearing.course.entity.Lesson;
import vn.elearning.backend_elearing.course.repository.EnrollmentRepository;
import vn.elearning.backend_elearing.course.repository.LessonRepository;
import vn.elearning.backend_elearing.document.dto.request.UpdateLessonDocumentRequest;
import vn.elearning.backend_elearing.document.dto.response.DocumentDownloadResponse;
import vn.elearning.backend_elearing.document.dto.response.LessonDocumentResponse;
import vn.elearning.backend_elearing.document.dto.response.LessonDocumentStatsResponse;
import vn.elearning.backend_elearing.document.entity.LessonDocument;
import vn.elearning.backend_elearing.document.enums.DocumentFileType;
import vn.elearning.backend_elearing.document.repository.LessonDocumentRepository;
import vn.elearning.backend_elearing.user.entity.User;
import vn.elearning.backend_elearing.user.enums.UserRole;
import vn.elearning.backend_elearing.user.repository.UserRepository;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class LessonDocumentServiceImplTest {
    @Mock
    private LessonDocumentRepository documentRepository;
    @Mock
    private LessonRepository lessonRepository;
    @Mock
    private EnrollmentRepository enrollmentRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private FileService fileService;
    @InjectMocks
    private LessonDocumentServiceImpl service;

    private User teacher;
    private User student;
    private Lesson lesson;
    private LessonDocument document;

    @BeforeEach
    void setUp() {
        teacher = User.builder().id(5L).role(UserRole.TEACHER).build();
        student = User.builder().id(9L).role(UserRole.STUDENT).build();
        Course course = Course.builder().id(3L).title("Spring Boot").teacher(teacher).build();
        Chapter chapter = Chapter.builder().id(2L).course(course).build();
        lesson = Lesson.builder().id(7L).lessonName("Giới thiệu").chapter(chapter).isFree(false).build();
        document = LessonDocument.builder()
                .id(100L).lesson(lesson).title("Slide").fileUrl("https://res.cloudinary.com/x/raw/upload/v1/a.pptx")
                .publicId("elearing/documents/a.pptx").fileName("a.pptx").fileType(DocumentFileType.SLIDE)
                .fileSize(1024L).uploadedBy(teacher)
                .build();
    }

    @Test
    void uploadsDocumentForCourseTeacher() {
        MockMultipartFile file = new MockMultipartFile("file", "C:\\fakepath\\bai-1.zip",
                "application/x-zip-compressed", new byte[]{1, 2, 3});
        when(userRepository.findById(5L)).thenReturn(Optional.of(teacher));
        when(lessonRepository.findWithCourseById(7L)).thenReturn(Optional.of(lesson));
        when(fileService.uploadDocument(file)).thenReturn(FileResponse.builder()
                .secureUrl("https://res.cloudinary.com/x/raw/upload/v1/b.zip").publicId("elearing/documents/b.zip").build());

        LessonDocumentResponse response = service.uploadDocument(7L, file, "  Mã nguồn  ", " ", 5L);

        assertEquals("Mã nguồn", response.title());
        assertNull(response.description());
        assertEquals("bai-1.zip", response.fileName());
        assertEquals(DocumentFileType.ZIP, response.fileType());
        assertEquals(3L, response.fileSize());
        assertEquals("Spring Boot", response.courseTitle());
        verify(fileService).deleteDocumentOnRollback("elearing/documents/b.zip");
        verify(documentRepository).save(any(LessonDocument.class));
    }

    @Test
    void rejectsUploadFromOtherTeacherBeforeCallingCloudinary() {
        MockMultipartFile file = new MockMultipartFile("file", "a.pdf", "application/pdf", new byte[]{1});
        when(userRepository.findById(6L)).thenReturn(Optional.of(User.builder().id(6L).role(UserRole.TEACHER).build()));
        when(lessonRepository.findWithCourseById(7L)).thenReturn(Optional.of(lesson));

        AppException exception = assertThrows(AppException.class,
                () -> service.uploadDocument(7L, file, "Tài liệu", null, 6L));

        assertEquals(ErrorCode.FORBIDDEN, exception.getErrorCode());
        verifyNoInteractions(fileService);
    }

    @Test
    void rejectsBlankTitle() {
        MockMultipartFile file = new MockMultipartFile("file", "a.pdf", "application/pdf", new byte[]{1});

        AppException exception = assertThrows(AppException.class,
                () -> service.uploadDocument(7L, file, "   ", null, 5L));

        assertEquals(ErrorCode.INVALID_REQUEST, exception.getErrorCode());
        verifyNoInteractions(fileService, lessonRepository);
    }

    @Test
    void enrolledStudentReadsLessonDocuments() {
        when(lessonRepository.findWithCourseById(7L)).thenReturn(Optional.of(lesson));
        when(userRepository.findById(9L)).thenReturn(Optional.of(student));
        when(enrollmentRepository.existsByUserIdAndCourseId(9L, 3L)).thenReturn(true);
        when(documentRepository.findByLesson_IdOrderByCreatedAtAscIdAsc(7L)).thenReturn(List.of(document));

        List<LessonDocumentResponse> documents = service.getLessonDocuments(7L, 9L);

        assertEquals(1, documents.size());
        assertEquals("Slide", documents.getFirst().title());
    }

    @Test
    void anyUserReadsDocumentsOfFreeLesson() {
        lesson.setIsFree(true);
        when(lessonRepository.findWithCourseById(7L)).thenReturn(Optional.of(lesson));
        when(userRepository.findById(9L)).thenReturn(Optional.of(student));

        assertDoesNotThrow(() -> service.getLessonDocuments(7L, 9L));
        verifyNoInteractions(enrollmentRepository);
    }

    @Test
    void rejectsStudentNotEnrolled() {
        when(lessonRepository.findWithCourseById(7L)).thenReturn(Optional.of(lesson));
        when(userRepository.findById(9L)).thenReturn(Optional.of(student));
        when(enrollmentRepository.existsByUserIdAndCourseId(9L, 3L)).thenReturn(false);

        AppException exception = assertThrows(AppException.class, () -> service.getLessonDocuments(7L, 9L));

        assertEquals(ErrorCode.LESSON_DOCUMENT_ACCESS_DENIED, exception.getErrorCode());
    }

    @Test
    void downloadIncrementsCountForEnrolledStudent() {
        when(documentRepository.findWithCourseById(100L)).thenReturn(Optional.of(document));
        when(userRepository.findById(9L)).thenReturn(Optional.of(student));
        when(enrollmentRepository.existsByUserIdAndCourseId(9L, 3L)).thenReturn(true);

        DocumentDownloadResponse response = service.downloadDocument(100L, 9L);

        assertEquals("a.pptx", response.fileName());
        verify(documentRepository).incrementDownloadCount(100L);
    }

    @Test
    void deleteRemovesRecordAndCloudinaryFile() {
        when(userRepository.findById(5L)).thenReturn(Optional.of(teacher));
        when(documentRepository.findWithCourseById(100L)).thenReturn(Optional.of(document));

        service.deleteDocument(100L, 5L);

        verify(documentRepository).delete(document);
        verify(fileService).deleteDocument("elearing/documents/a.pptx");
    }

    @Test
    void hidesDocumentOfOtherTeacher() {
        when(userRepository.findById(6L)).thenReturn(Optional.of(User.builder().id(6L).role(UserRole.TEACHER).build()));
        when(documentRepository.findWithCourseById(100L)).thenReturn(Optional.of(document));

        AppException exception = assertThrows(AppException.class,
                () -> service.updateDocument(100L, new UpdateLessonDocumentRequest("Mới", null), 6L));

        assertEquals(ErrorCode.LESSON_DOCUMENT_NOT_FOUND, exception.getErrorCode());
    }

    @Test
    void adminUpdatesAnyDocument() {
        when(userRepository.findById(1L)).thenReturn(Optional.of(User.builder().id(1L).role(UserRole.ADMIN).build()));
        when(documentRepository.findWithCourseById(100L)).thenReturn(Optional.of(document));

        LessonDocumentResponse response =
                service.updateDocument(100L, new UpdateLessonDocumentRequest(" Slide mới ", "Mô tả"), 1L);

        assertEquals("Slide mới", response.title());
        assertEquals("Mô tả", response.description());
    }

    @Test
    void sumsStatsByFileType() {
        when(documentRepository.countByFileTypeForTeacher(5L)).thenReturn(List.of(
                new Object[]{DocumentFileType.PDF, 2L, 10L},
                new Object[]{DocumentFileType.ZIP, 1L, 5L}));

        LessonDocumentStatsResponse stats = service.getMyStats(5L);

        assertEquals(3L, stats.total());
        assertEquals(15L, stats.totalDownloads());
        assertEquals(2L, stats.pdf());
        assertEquals(1L, stats.zip());
        assertEquals(0L, stats.slide());
    }
}
