package vn.elearning.backend_elearing.exercises.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

// orderIndex do backend gán theo vị trí trong mảng
public record OptionRequest(
        @NotBlank(message = "Nội dung lựa chọn không được để trống")
        @Size(max = 1000, message = "Nội dung lựa chọn tối đa 1000 ký tự")
        String content,

        @NotNull(message = "Phải xác định lựa chọn đúng hay sai")
        Boolean isCorrect
) {
}
