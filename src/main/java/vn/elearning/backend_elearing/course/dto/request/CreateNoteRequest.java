package vn.elearning.backend_elearing.course.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import vn.elearning.backend_elearing.course.enums.NoteTag;

/** Tạo ghi chú tại một mốc của bài học. */
public record CreateNoteRequest(
        @NotNull(message = "Vui lòng chọn bài học")
        @Positive(message = "Bài học không hợp lệ")
        Long lessonId,

        @NotNull(message = "Vui lòng nhập mốc video")
        @PositiveOrZero(message = "Mốc video không được âm")
        Integer videoTimestamp,

        @NotBlank(message = "Vui lòng nhập nội dung ghi chú")
        @Size(max = 2000, message = "Ghi chú tối đa 2000 ký tự")
        String content,

        @NotNull(message = "Vui lòng chọn nhãn")
        NoteTag tag
) {
}
