package vn.elearning.backend_elearing.comon.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import vn.elearning.backend_elearing.comon.dto.ApiResponse;
import vn.elearning.backend_elearing.comon.dto.FileResponse;
import vn.elearning.backend_elearing.comon.service.FileService;

@RestController
@RequestMapping("/api/v1/files")
@RequiredArgsConstructor
@Tag(name = "File", description = "Image, video and document uploads")
public class FileController {
    private final FileService fileService;

    @PostMapping(value = "/upload/image", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "Upload an image")
    public ApiResponse<FileResponse> uploadImage(@RequestPart("file") MultipartFile file) {
        FileResponse response = fileService.uploadImage(file);
        return ApiResponse.success("Tải tệp tin lên Cloudinary thành công", response);
    }

    @PostMapping(value = "/upload/video", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "Upload a video")
    public ApiResponse<FileResponse> uploadVideo(@RequestPart("file") MultipartFile file) {
        FileResponse response = fileService.uploadVideo(file);
        return ApiResponse.success("Tải tệp tin lên Cloudinary thành công", response);
    }

    @PostMapping(value = "/upload/document", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "Upload a document (PDF, Word, PowerPoint)")
    public ApiResponse<FileResponse> uploadDocument(@RequestPart("file") MultipartFile file) {
        FileResponse response = fileService.uploadDocument(file);
        return ApiResponse.success("Tải tệp tin lên Cloudinary thành công", response);
    }
}
