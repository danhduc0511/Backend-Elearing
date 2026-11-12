package vn.elearning.backend_elearing.comon.service;

import org.springframework.web.multipart.MultipartFile;
import vn.elearning.backend_elearing.comon.dto.FileResponse;

public interface FileService {
    FileResponse uploadImage(MultipartFile file);
    FileResponse uploadVideo(MultipartFile file);
}
