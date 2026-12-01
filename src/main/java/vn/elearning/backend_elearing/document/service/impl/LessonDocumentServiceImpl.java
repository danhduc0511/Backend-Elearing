package vn.elearning.backend_elearing.document.service.impl;

import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import vn.elearning.backend_elearing.comon.dto.FileResponse;
import vn.elearning.backend_elearing.comon.dto.PageResponse;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;
import vn.elearning.backend_elearing.comon.service.FileService;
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
import vn.elearning.backend_elearing.document.service.LessonDocumentService;
import vn.elearning.backend_elearing.user.entity.User;
import vn.elearning.backend_elearing.user.enums.UserRole;
import vn.elearning.backend_elearing.user.repository.UserRepository;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class LessonDocumentServiceImpl implements LessonDocumentService {
    private static final int MAX_TITLE_LENGTH = 255;
    private static final int MAX_DESCRIPTION_LENGTH = 500;
    private static final int MAX_FILE_NAME_LENGTH = 255;

    // Loại tài liệu suy ra từ MIME (danh sách MIME hợp lệ do FileService kiểm tra)
    private static final Map<String, DocumentFileType> FILE_TYPES = Map.of(
            "application/pdf", DocumentFileType.PDF,
            "application/msword", DocumentFileType.DOC,
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document", DocumentFileType.DOC,
            "application/vnd.ms-powerpoint", DocumentFileType.SLIDE,
            "application/vnd.openxmlformats-officedocument.presentationml.presentation", DocumentFileType.SLIDE,
            "application/zip", DocumentFileType.ZIP,
            "application/x-zip-compressed", DocumentFileType.ZIP
    );

    private final LessonDocumentRepository documentRepository;
    private final LessonRepository lessonRepository;
    private final EnrollmentRepository enrollmentRepository;
    private final UserRepository userRepository;
    private final FileService fileService;

    @Override
    @Transactional
    public LessonDocumentResponse uploadDocument(Long lessonId, MultipartFile file, String title,
                                                 String description, Long userId) {
        // 1. Kiểm tra dữ liệu form
        String cleanTitle = title == null ? "" : title.trim();
        String cleanDescription = description == null || description.isBlank() ? null : description.trim();
        if (cleanTitle.isEmpty() || cleanTitle.length() > MAX_TITLE_LENGTH
                || (cleanDescription != null && cleanDescription.length() > MAX_DESCRIPTION_LENGTH)) {
            throw new AppException(ErrorCode.INVALID_REQUEST);
        }
        if (file == null) {
            throw new AppException(ErrorCode.FILE_EMPTY);
        }

        // 2. Kiểm tra quyền TRƯỚC khi đẩy file lên Cloudinary
        User user = getUser(userId);
        Lesson lesson = lessonRepository.findWithCourseById(lessonId)
                .orElseThrow(() -> new AppException(ErrorCode.LESSON_NOT_FOUND));
        if (!canManage(user, lesson.getChapter().getCourse())) {
            throw new AppException(ErrorCode.FORBIDDEN);
        }

        // 3. Tải file lên Cloudinary (FileService kiểm tra rỗng, dung lượng, định dạng)
        FileResponse uploaded = fileService.uploadDocument(file);
        // Lưu DB thất bại thì xóa file vừa tải lên để không bị mồ côi
        fileService.deleteDocumentOnRollback(uploaded.publicId());

        // 4. Lưu bản ghi tài liệu
        LessonDocument document = LessonDocument.builder()
                .lesson(lesson)
                .title(cleanTitle)
                .description(cleanDescription)
                .fileUrl(uploaded.secureUrl())
                .publicId(uploaded.publicId())
                .fileName(toFileName(file.getOriginalFilename(), cleanTitle))
                .fileType(FILE_TYPES.getOrDefault(file.getContentType().toLowerCase(Locale.ROOT), DocumentFileType.DOC))
                .fileSize(file.getSize())
                .uploadedBy(user)
                .build();
        documentRepository.save(document);
        return toResponse(document);
    }

    @Override
    @Transactional
    public LessonDocumentResponse updateDocument(Long documentId, UpdateLessonDocumentRequest request, Long userId) {
        // 1. Lấy tài liệu mà người gọi được quyền sửa
        LessonDocument document = getManagedDocument(documentId, getUser(userId));

        // 2. Chỉ sửa tiêu đề và mô tả
        document.setTitle(request.title().trim());
        document.setDescription(request.description() == null || request.description().isBlank()
                ? null : request.description().trim());
        documentRepository.save(document);
        return toResponse(document);
    }

    @Override
    @Transactional
    public void deleteDocument(Long documentId, Long userId) {
        // 1. Lấy tài liệu mà người gọi được quyền xóa
        LessonDocument document = getManagedDocument(documentId, getUser(userId));

        // 2. Xóa bản ghi, file Cloudinary được xóa sau khi transaction commit
        documentRepository.delete(document);
        fileService.deleteDocument(document.getPublicId());
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<LessonDocumentResponse> getMyDocuments(Long userId, Long courseId, Long lessonId,
                                                               DocumentFileType fileType, String keyword,
                                                               int page, int size) {
        if (page < 1 || size <= 0) {
            throw new AppException(ErrorCode.INVALID_REQUEST);
        }

        // 1. Tài liệu thuộc các khóa học do người gọi giảng dạy, áp các bộ lọc có giá trị
        Specification<LessonDocument> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            var course = root.get("lesson").get("chapter").get("course");
            predicates.add(cb.equal(course.get("teacher").get("id"), userId));
            if (courseId != null) {
                predicates.add(cb.equal(course.get("id"), courseId));
            }
            if (lessonId != null) {
                predicates.add(cb.equal(root.get("lesson").get("id"), lessonId));
            }
            if (fileType != null) {
                predicates.add(cb.equal(root.get("fileType"), fileType));
            }
            if (keyword != null && !keyword.isBlank()) {
                predicates.add(cb.like(cb.lower(root.get("title")),
                        "%" + keyword.trim().toLowerCase(Locale.ROOT) + "%"));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };

        // 2. Mới tải lên đứng trước
        Page<LessonDocument> documents = documentRepository.findAll(spec,
                PageRequest.of(page - 1, size, Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id"))));
        return PageResponse.<LessonDocumentResponse>builder()
                .content(documents.getContent().stream().map(this::toResponse).toList())
                .page(documents.getNumber() + 1)
                .size(documents.getSize())
                .totalElements(documents.getTotalElements())
                .totalPages(documents.getTotalPages())
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public LessonDocumentStatsResponse getMyStats(Long userId) {
        // 1. Đếm số tài liệu và tổng lượt tải theo từng loại file
        Map<DocumentFileType, Long> counts = new EnumMap<>(DocumentFileType.class);
        long total = 0;
        long downloads = 0;
        for (Object[] row : documentRepository.countByFileTypeForTeacher(userId)) {
            long count = ((Number) row[1]).longValue();
            counts.put((DocumentFileType) row[0], count);
            total += count;
            downloads += ((Number) row[2]).longValue();
        }

        // 2. Trả số liệu cho các thẻ KPI
        return LessonDocumentStatsResponse.builder()
                .total(total)
                .totalDownloads(downloads)
                .pdf(counts.getOrDefault(DocumentFileType.PDF, 0L))
                .doc(counts.getOrDefault(DocumentFileType.DOC, 0L))
                .slide(counts.getOrDefault(DocumentFileType.SLIDE, 0L))
                .zip(counts.getOrDefault(DocumentFileType.ZIP, 0L))
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public List<LessonDocumentResponse> getLessonDocuments(Long lessonId, Long userId) {
        // 1. Kiểm tra người gọi được xem tài liệu của bài học
        Lesson lesson = lessonRepository.findWithCourseById(lessonId)
                .orElseThrow(() -> new AppException(ErrorCode.LESSON_NOT_FOUND));
        checkCanRead(getUser(userId), lesson);

        // 2. Tài liệu theo thứ tự tải lên
        return documentRepository.findByLesson_IdOrderByCreatedAtAscIdAsc(lessonId).stream()
                .map(this::toResponse)
                .toList();
    }

    @Override
    @Transactional
    public DocumentDownloadResponse downloadDocument(Long documentId, Long userId) {
        // 1. Kiểm tra người gọi được xem tài liệu của bài học chứa tài liệu
        LessonDocument document = documentRepository.findWithCourseById(documentId)
                .orElseThrow(() -> new AppException(ErrorCode.LESSON_DOCUMENT_NOT_FOUND));
        checkCanRead(getUser(userId), document.getLesson());

        // 2. Tăng lượt tải trong DB (không mất lượt khi tải đồng thời) và trả link file
        documentRepository.incrementDownloadCount(documentId);
        return new DocumentDownloadResponse(document.getFileUrl(), document.getFileName());
    }

    private User getUser(Long userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new AppException(ErrorCode.USER_NOT_FOUND));
    }

    private boolean canManage(User user, Course course) {
        return user.getRole() == UserRole.ADMIN || course.getTeacher().getId().equals(user.getId());
    }

    // Được xem: giảng viên chủ khóa, admin, bài học thử, hoặc học viên đã đăng ký khóa
    private void checkCanRead(User user, Lesson lesson) {
        Course course = lesson.getChapter().getCourse();
        if (canManage(user, course)
                || Boolean.TRUE.equals(lesson.getIsFree())
                || enrollmentRepository.existsByUserIdAndCourseId(user.getId(), course.getId())) {
            return;
        }
        throw new AppException(ErrorCode.LESSON_DOCUMENT_ACCESS_DENIED);
    }

    // Tài liệu ngoài khóa của người gọi (trừ admin) trả 404 để không lộ sự tồn tại
    private LessonDocument getManagedDocument(Long documentId, User user) {
        LessonDocument document = documentRepository.findWithCourseById(documentId)
                .orElseThrow(() -> new AppException(ErrorCode.LESSON_DOCUMENT_NOT_FOUND));
        if (!canManage(user, document.getLesson().getChapter().getCourse())) {
            throw new AppException(ErrorCode.LESSON_DOCUMENT_NOT_FOUND);
        }
        return document;
    }

    // Lấy tên file gốc, bỏ đường dẫn mà một số trình duyệt gửi kèm
    private String toFileName(String originalName, String fallback) {
        String name = originalName == null ? "" : originalName.replace('\\', '/');
        name = name.substring(name.lastIndexOf('/') + 1).trim();
        if (name.isEmpty()) {
            name = fallback;
        }
        return name.length() > MAX_FILE_NAME_LENGTH ? name.substring(0, MAX_FILE_NAME_LENGTH) : name;
    }

    private LessonDocumentResponse toResponse(LessonDocument document) {
        Lesson lesson = document.getLesson();
        Course course = lesson.getChapter().getCourse();
        return LessonDocumentResponse.builder()
                .id(document.getId())
                .title(document.getTitle())
                .description(document.getDescription())
                .fileUrl(document.getFileUrl())
                .fileName(document.getFileName())
                .fileType(document.getFileType())
                .fileSize(document.getFileSize())
                .downloadCount(document.getDownloadCount() == null ? 0 : document.getDownloadCount())
                .lessonId(lesson.getId())
                .lessonName(lesson.getLessonName())
                .courseId(course.getId())
                .courseTitle(course.getTitle())
                .createdAt(document.getCreatedAt())
                .build();
    }
}
