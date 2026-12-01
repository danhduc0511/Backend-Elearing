package vn.elearning.backend_elearing.comon.service;

import com.cloudinary.Cloudinary;
import com.cloudinary.Uploader;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.multipart.MultipartFile;
import vn.elearning.backend_elearing.comon.dto.FileResponse;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;

import java.io.IOException;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class FileServiceImplTest {
    private static final long MB = 1024 * 1024;
    private static final String OLD_IMAGE_URL =
            "https://res.cloudinary.com/demo/image/upload/v1700000000/elearing/images/old.jpg";

    private Uploader uploader;
    private FileServiceImpl fileService;

    @BeforeEach
    void setUp() throws IOException {
        Cloudinary cloudinary = mock(Cloudinary.class);
        uploader = mock(Uploader.class);
        when(cloudinary.uploader()).thenReturn(uploader);
        when(uploader.upload(any(), any(Map.class))).thenReturn(Map.of(
                "secure_url", "https://example.com/asset",
                "public_id", "elearing/asset"));
        fileService = new FileServiceImpl(cloudinary);
    }

    @ParameterizedTest
    @CsvSource({
            "image, image/png, elearing/images, image",
            "video, video/mp4, elearing/videos, video",
            "document, application/pdf, elearing/documents, raw",
            "document, application/vnd.openxmlformats-officedocument.wordprocessingml.document, elearing/documents, raw"
    })
    @SuppressWarnings("unchecked")
    void uploadsToFolderAndResourceTypeOfKind(String kind, String contentType,
                                              String folder, String resourceType) throws IOException {
        FileResponse response = upload(kind, file(contentType, 3));

        ArgumentCaptor<Map> options = ArgumentCaptor.forClass(Map.class);
        verify(uploader).upload(any(), options.capture());
        assertEquals(folder, options.getValue().get("folder"));
        assertEquals(resourceType, options.getValue().get("resource_type"));
        assertEquals("https://example.com/asset", response.secureUrl());
        assertEquals("elearing/asset", response.publicId());
    }

    @ParameterizedTest
    @CsvSource({
            "slide.PPTX, .pptx",
            "khong-duoi, ''",
            "la.p#f, ''"
    })
    @SuppressWarnings("unchecked")
    void documentPublicIdKeepsOriginalExtension(String filename, String extension) throws IOException {
        MultipartFile document = file("application/pdf", 3);
        when(document.getOriginalFilename()).thenReturn(filename);

        fileService.uploadDocument(document);

        ArgumentCaptor<Map> options = ArgumentCaptor.forClass(Map.class);
        verify(uploader).upload(any(), options.capture());
        String publicId = (String) options.getValue().get("public_id");
        assertEquals(36 + extension.length(), publicId.length());
        assertTrue(publicId.endsWith(extension));
    }

    @Test
    @SuppressWarnings("unchecked")
    void imageUploadKeepsGeneratedPublicId() throws IOException {
        fileService.uploadImage(file("image/png", 3));

        ArgumentCaptor<Map> options = ArgumentCaptor.forClass(Map.class);
        verify(uploader).upload(any(), options.capture());
        assertFalse(options.getValue().containsKey("public_id"));
    }

    @ParameterizedTest
    @CsvSource({
            "image, video/mp4",
            "image, application/pdf",
            "video, image/png",
            "video, application/pdf",
            "document, image/png",
            "document, video/mp4"
    })
    void rejectsContentTypeOfOtherKind(String kind, String contentType) {
        assertError(ErrorCode.INVALID_FILE_FORMAT, () -> upload(kind, file(contentType, 3)));
    }

    @ParameterizedTest
    @CsvSource({
            "image, image/png, 10",
            "video, video/mp4, 100",
            "document, application/pdf, 10"
    })
    void rejectsFileLargerThanLimitOfKind(String kind, String contentType, long limitMb) {
        assertError(ErrorCode.FILE_TOO_LARGE,
                () -> upload(kind, file(contentType, limitMb * MB + 1)));
    }

    @Test
    void acceptsVideoLargerThanImageLimit() {
        upload("video", file("video/mp4", 50 * MB));
    }

    @Test
    void rejectsEmptyFile() {
        assertError(ErrorCode.FILE_EMPTY, () -> upload("document", file("application/pdf", 0)));
    }

    private void assertError(ErrorCode code, Runnable action) {
        AppException exception = assertThrows(AppException.class, action::run);
        assertEquals(code, exception.getErrorCode());
        verifyNoInteractions(uploader);
    }

    private FileResponse upload(String kind, MultipartFile file) {
        return switch (kind) {
            case "image" -> fileService.uploadImage(file);
            case "video" -> fileService.uploadVideo(file);
            default -> fileService.uploadDocument(file);
        };
    }

    // File giả: chỉ khai báo kích thước, không cấp phát dữ liệu lớn
    private MultipartFile file(String contentType, long size) {
        MultipartFile file = mock(MultipartFile.class);
        when(file.isEmpty()).thenReturn(size == 0);
        when(file.getSize()).thenReturn(size);
        when(file.getContentType()).thenReturn(contentType);
        try {
            when(file.getBytes()).thenReturn(new byte[]{1, 2, 3});
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
        return file;
    }

    @ParameterizedTest
    @CsvSource({
            "https://res.cloudinary.com/demo/image/upload/v1700000000/elearing/images/old.jpg, elearing/images/old, image",
            "https://res.cloudinary.com/demo/video/upload/v1700000000/elearing/videos/old.mp4, elearing/videos/old, video"
    })
    @SuppressWarnings("unchecked")
    void deletesFileImmediatelyOutsideTransaction(String url, String publicId, String resourceType) throws IOException {
        fileService.deleteByUrl(url);

        ArgumentCaptor<Map> options = ArgumentCaptor.forClass(Map.class);
        verify(uploader).destroy(eq(publicId), options.capture());
        assertEquals(resourceType, options.getValue().get("resource_type"));
        assertEquals(true, options.getValue().get("invalidate"));
    }

    @Test
    void deletesFileOnlyAfterTransactionCommits() throws IOException {
        TransactionSynchronizationManager.initSynchronization();
        try {
            fileService.deleteByUrl(OLD_IMAGE_URL);
            verify(uploader, never()).destroy(any(), any(Map.class));

            TransactionSynchronizationManager.getSynchronizations()
                    .forEach(TransactionSynchronization::afterCommit);
            verify(uploader).destroy(eq("elearing/images/old"), any(Map.class));
        } finally {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {
            "  ",
            "https://example.com/avatar.png",
            "https://res.cloudinary.com/demo/image/upload/v1700000000/other/old.jpg"
    })
    void skipsDeleteForUrlOutsideApp(String url) throws IOException {
        fileService.deleteByUrl(url);

        verify(uploader, never()).destroy(any(), any(Map.class));
    }

    @Test
    void ignoresCloudinaryErrorWhenDeleting() throws IOException {
        doThrow(new IOException("network")).when(uploader).destroy(any(), any(Map.class));

        assertDoesNotThrow(() -> fileService.deleteByUrl(OLD_IMAGE_URL));
    }
}
