package vn.elearning.backend_elearing.document.dto.response;

public record DocumentDownloadResponse(
        String fileUrl,
        String fileName
) {
}
