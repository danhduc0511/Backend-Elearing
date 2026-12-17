package vn.elearning.backend_elearing.notification.dto;

/** Nội dung một thông báo trong app. {@code link} là đường dẫn FE (tương đối), có thể null. */
public record InAppContent(String title, String content, String link) {
}
