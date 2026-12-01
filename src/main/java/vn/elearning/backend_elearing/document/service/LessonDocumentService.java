package vn.elearning.backend_elearing.document.service;

import org.springframework.web.multipart.MultipartFile;
import vn.elearning.backend_elearing.document.dto.request.UpdateLessonDocumentRequest;
import vn.elearning.backend_elearing.document.dto.response.DocumentDownloadResponse;
import vn.elearning.backend_elearing.document.dto.response.LessonDocumentResponse;
import vn.elearning.backend_elearing.document.dto.response.LessonDocumentStatsResponse;
import vn.elearning.backend_elearing.document.enums.DocumentFileType;
import vn.elearning.backend_elearing.comon.dto.PageResponse;

import java.util.List;

public interface LessonDocumentService {
    LessonDocumentResponse uploadDocument(Long lessonId, MultipartFile file, String title, String description,
                                          Long userId);

    LessonDocumentResponse updateDocument(Long documentId, UpdateLessonDocumentRequest request, Long userId);

    void deleteDocument(Long documentId, Long userId);

    PageResponse<LessonDocumentResponse> getMyDocuments(Long userId, Long courseId, Long lessonId,
                                                        DocumentFileType fileType, String keyword,
                                                        int page, int size);

    LessonDocumentStatsResponse getMyStats(Long userId);

    List<LessonDocumentResponse> getLessonDocuments(Long lessonId, Long userId);

    DocumentDownloadResponse downloadDocument(Long documentId, Long userId);
}
