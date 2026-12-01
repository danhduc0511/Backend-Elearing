package vn.elearning.backend_elearing.comon.service;

import org.springframework.web.multipart.MultipartFile;
import vn.elearning.backend_elearing.comon.dto.FileResponse;

public interface FileService {
    FileResponse uploadImage(MultipartFile file);
    FileResponse uploadVideo(MultipartFile file);
    FileResponse uploadDocument(MultipartFile file);
    void deleteByUrl(String url);

    // Xóa tài liệu (raw) theo public_id; trong transaction thì chỉ xóa sau khi commit
    void deleteDocument(String publicId);

    // Xóa tài liệu vừa tải lên nếu transaction hiện tại rollback (tránh file mồ côi)
    void deleteDocumentOnRollback(String publicId);
}
