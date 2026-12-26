package vn.elearning.backend_elearing.course.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import vn.elearning.backend_elearing.course.enums.NoteTag;

/** Sửa ghi chú; bài học và mốc video giữ nguyên. */
public record UpdateNoteRequest(
        @NotBlank(message = "Vui lòng nhập nội dung ghi chú")
        @Size(max = 2000, message = "Ghi chú tối đa 2000 ký tự")
        String content,

        @NotNull(message = "Vui lòng chọn nhãn")
        NoteTag tag
) {
}
