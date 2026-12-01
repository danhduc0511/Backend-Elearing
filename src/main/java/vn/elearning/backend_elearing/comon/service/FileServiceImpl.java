package vn.elearning.backend_elearing.comon.service;

import com.cloudinary.Cloudinary;
import com.cloudinary.utils.ObjectUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;
import vn.elearning.backend_elearing.comon.dto.FileResponse;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;
import vn.elearning.backend_elearing.comon.util.CloudinaryUtils;

import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class FileServiceImpl implements FileService {
    private static final long MB = 1024 * 1024;

    // Giới hạn theo gói free của Cloudinary
    private static final long MAX_IMAGE_SIZE = 10 * MB;
    private static final long MAX_VIDEO_SIZE = 100 * MB;
    private static final long MAX_DOCUMENT_SIZE = 10 * MB;

    private static final String DEFAULT_FOLDER_IMAGE = "elearing/images";
    private static final String DEFAULT_FOLDER_VIDEO = "elearing/videos";
    private static final String DEFAULT_FOLDER_DOCUMENT = "elearing/documents";

    private static final List<String> IMAGE_TYPES = List.of(
            "image/jpg", "image/jpeg", "image/png", "image/webp");
    private static final List<String> VIDEO_TYPES = List.of(
            "video/mp4", "video/quicktime", "video/webm");
    private static final List<String> DOCUMENT_TYPES = List.of(
            "application/pdf", "application/msword", "application/vnd.ms-powerpoint",
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
            "application/vnd.openxmlformats-officedocument.presentationml.presentation",
            "application/zip", "application/x-zip-compressed");

    private final Cloudinary cloudinary;

    @Override
    public FileResponse uploadImage(MultipartFile file) {
        return upload(file, IMAGE_TYPES, MAX_IMAGE_SIZE, DEFAULT_FOLDER_IMAGE, "image");
    }

    @Override
    public FileResponse uploadVideo(MultipartFile file) {
        return upload(file, VIDEO_TYPES, MAX_VIDEO_SIZE, DEFAULT_FOLDER_VIDEO, "video");
    }

    @Override
    public FileResponse uploadDocument(MultipartFile file) {
        // Tài liệu lưu dạng raw: Cloudinary chỉ lưu và trả link tải
        return upload(file, DOCUMENT_TYPES, MAX_DOCUMENT_SIZE, DEFAULT_FOLDER_DOCUMENT, "raw");
    }

    @Override
    public void deleteByUrl(String url) {
        // 1. Bóc public_id và loại file (image/video) từ URL; không phải file của ứng dụng thì bỏ qua
        String publicId = CloudinaryUtils.extractPublicId(url);
        String resourceType = CloudinaryUtils.extractResourceType(url);
        if (publicId == null || resourceType == null) {
            return;
        }

        // 2. Đang trong transaction -> chỉ xóa sau khi DB commit thành công
        //    (rollback thì DB vẫn trỏ tới file cũ nên không được xóa)
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    destroy(publicId, resourceType);
                }
            });
            return;
        }

        // 3. Ngoài transaction -> xóa ngay
        destroy(publicId, resourceType);
    }

    @Override
    public void deleteDocument(String publicId) {
        if (publicId == null || publicId.isBlank()) {
            return;
        }
        // 1. Đang trong transaction -> chỉ xóa sau khi DB commit thành công
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    destroy(publicId, "raw");
                }
            });
            return;
        }
        // 2. Ngoài transaction -> xóa ngay
        destroy(publicId, "raw");
    }

    @Override
    public void deleteDocumentOnRollback(String publicId) {
        if (publicId == null || publicId.isBlank() || !TransactionSynchronizationManager.isSynchronizationActive()) {
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                if (status == STATUS_ROLLED_BACK) {
                    destroy(publicId, "raw");
                }
            }
        });
    }

    private void destroy(String publicId, String resourceType) {
        try {
            cloudinary.uploader().destroy(publicId, ObjectUtils.asMap(
                    "resource_type", resourceType,
                    "invalidate", true
            ));
        } catch (IOException | RuntimeException e) {
            // Bỏ qua lỗi: dọn file cũ thất bại không được làm hỏng thao tác cập nhật của người dùng
        }
    }

    private FileResponse upload(MultipartFile file, List<String> allowedTypes, long maxSize,
                                String folder, String resourceType) {
        // 1. Kiểm tra nếu file không có nội dung (0 byte)
        if (file.isEmpty()) {
            throw new AppException(ErrorCode.FILE_EMPTY);
        }

        // 2. Kiểm tra dung lượng tối đa của loại tải lên
        if (file.getSize() > maxSize) {
            throw new AppException(ErrorCode.FILE_TOO_LARGE);
        }

        // 3. Kiểm tra định dạng đúng với loại tải lên
        String contentType = file.getContentType();
        if (contentType == null || !allowedTypes.contains(contentType.toLowerCase())) {
            throw new AppException(ErrorCode.INVALID_FILE_FORMAT);
        }

        // 4. Tải lên Cloudinary; file raw tự đặt public_id kèm đuôi gốc để link tải về mở được (vd: .pdf)
        try {
            Map<String, Object> options = new HashMap<>(Map.of(
                    "folder", folder,
                    "resource_type", resourceType
            ));
            if ("raw".equals(resourceType)) {
                options.put("public_id", UUID.randomUUID() + extensionOf(file.getOriginalFilename()));
            }
            Map uploadResult = cloudinary.uploader().upload(file.getBytes(), options);
            return FileResponse.builder()
                    .secureUrl(uploadResult.get("secure_url").toString())
                    .publicId(uploadResult.get("public_id").toString())
                    .build();
        } catch (IOException e) {
            throw new AppException(ErrorCode.FILE_UPLOAD_ERROR);
        }
    }

    // Lấy đuôi file (".pdf"), chỉ giữ chữ/số thường; không có đuôi hợp lệ thì trả rỗng
    private static String extensionOf(String filename) {
        if (filename == null) {
            return "";
        }
        int dot = filename.lastIndexOf('.');
        if (dot < 0 || dot == filename.length() - 1) {
            return "";
        }
        String ext = filename.substring(dot + 1).toLowerCase(Locale.ROOT);
        return ext.matches("[a-z0-9]{1,10}") ? "." + ext : "";
    }
}
