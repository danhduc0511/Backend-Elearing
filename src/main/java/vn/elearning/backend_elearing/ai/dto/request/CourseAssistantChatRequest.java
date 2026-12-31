package vn.elearning.backend_elearing.ai.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

// Câu hỏi mới kèm các lượt chat gần nhất trong phiên (BE không lưu lịch sử)
public record CourseAssistantChatRequest(
        @NotBlank(message = "Câu hỏi không được để trống")
        @Size(max = 500, message = "Câu hỏi tối đa 500 ký tự")
        String message,

        // Không gửi thì coi như bắt đầu hội thoại mới
        @Size(max = 10, message = "Lịch sử tối đa 10 lượt")
        List<@NotNull @Valid ChatTurn> history
) {

    public enum ChatRole { USER, ASSISTANT }

    public record ChatTurn(
            @NotNull(message = "Vai trò lượt chat không được để trống")
            ChatRole role,

            @NotBlank(message = "Nội dung lượt chat không được để trống")
            @Size(max = 2000, message = "Nội dung lượt chat tối đa 2000 ký tự")
            String content,

            // Tên các khóa đã hiện thẻ ở lượt ASSISTANT, đúng thứ tự trên màn hình; không bắt buộc
            @Size(max = 3, message = "Mỗi lượt tối đa 3 tên khóa học")
            List<@NotBlank(message = "Tên khóa học không được để trống")
                 @Size(max = 255, message = "Tên khóa học tối đa 255 ký tự") String> courseTitles
    ) {
    }

    public List<ChatTurn> historyOrEmpty() {
        return history == null ? List.of() : history;
    }
}
