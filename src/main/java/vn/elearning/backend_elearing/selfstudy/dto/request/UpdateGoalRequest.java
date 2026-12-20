package vn.elearning.backend_elearing.selfstudy.dto.request;

import jakarta.validation.constraints.*;

import java.time.LocalDate;
import java.util.List;

public record UpdateGoalRequest(
        @NotBlank(message = "Tên kỹ năng không được để trống")
        @Size(max = 100, message = "Tên kỹ năng tối đa 100 ký tự")
        String skillName,

        // Tùy chọn; có thì phải từ hôm nay trở đi
        @FutureOrPresent(message = "Ngày đích phải từ hôm nay trở đi")
        LocalDate targetDate,

        // Thứ tự trong mảng là thứ tự hiển thị lộ trình; gửi mảng rỗng nếu chưa chọn khóa
        @NotNull(message = "Danh sách khóa không được để trống")
        @Size(max = 5, message = "Chọn tối đa 5 khóa")
        List<@NotNull @Positive Long> courseIds,

        @NotNull(message = "Số việc mỗi ngày không được để trống")
        @Min(value = 1, message = "Số việc mỗi ngày tối thiểu là 1")
        @Max(value = 20, message = "Số việc mỗi ngày tối đa là 20")
        Integer dailyLimit
) {
}
