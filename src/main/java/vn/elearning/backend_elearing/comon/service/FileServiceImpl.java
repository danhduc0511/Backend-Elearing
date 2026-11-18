package vn.elearning.backend_elearing.comon.service;

import com.cloudinary.Cloudinary;
import com.cloudinary.utils.ObjectUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import vn.elearning.backend_elearing.comon.dto.FileResponse;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;

import java.io.IOException;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class FileServiceImpl implements FileService {
    private static final long MAX_FILE_SIZE = 1024 * 1024 * 50;
    private static final String DEFAULT_FOLDER_VIDEO = "elearing/videos";
    private static final String DEFAULT_FOLDER_IMAGE = "elearing/images";
    private static final List<String> ALLOWED_FILE_TYPES = Arrays.asList(
            "image/jpg", "image/webp", "image/jpeg", "image/png",
            "video/mp4", "video/quicktime", "video/webm",
            "application/pdf", "application/msword", "application/vnd.ms-powerpoint",
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
            "application/vnd.openxmlformats-officedocument.presentationml.presentation"
    );

    private final Cloudinary cloudinary;

    private void validateFile(MultipartFile file) {
        // 1. Kiểm tra nếu file không có nội dung (0 byte)
        if (file.isEmpty()) {
            throw new AppException(ErrorCode.FILE_EMPTY);
        }

        // 2. Kiểm tra dung lượng tối đa
        if (file.getSize() > MAX_FILE_SIZE) {
            throw new AppException(ErrorCode.FILE_TOO_LARGE);
        }

        // 3. Kiểm tra file dạng ảnh hợp lệ
        String contentType = file.getContentType();
        if (contentType == null || !ALLOWED_FILE_TYPES.contains(contentType.toLowerCase())) {
            throw new AppException(ErrorCode.INVALID_FILE_FORMAT);
        }

    }

    @Override
    public FileResponse uploadImage(MultipartFile file) {
        validateFile(file);
        try {
            Map uploadResult = cloudinary.uploader().upload(file.getBytes(), ObjectUtils.asMap(
                    "folder", DEFAULT_FOLDER_IMAGE,
                    "resource_type", "image"
            ));
            return FileResponse.builder()
                    .secureUrl(uploadResult.get("secure_url").toString())
                    .publicId(uploadResult.get("public_id").toString())
                    .build();
        } catch (IOException e) {
            throw new AppException(ErrorCode.FILE_UPLOAD_ERROR);
        }
    }

    @Override
    public FileResponse uploadVideo(MultipartFile file) {
        validateFile(file);
        try {
            Map uploadResult = cloudinary.uploader().upload(file.getBytes(), ObjectUtils.asMap(
                    "folder", DEFAULT_FOLDER_VIDEO,
                    "resource_type", "video"
            ));
            return FileResponse.builder()
                    .secureUrl(uploadResult.get("secure_url").toString())
                    .publicId(uploadResult.get("public_id").toString())
                    .build();
        } catch (IOException e) {
            throw new AppException(ErrorCode.FILE_UPLOAD_ERROR);
        }
    }
}
