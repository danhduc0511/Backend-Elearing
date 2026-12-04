package vn.elearning.backend_elearing.comon.dto;

import lombok.Builder;
import org.springframework.data.domain.Page;

import java.util.List;

@Builder
public record PageResponse<T>(
        List<T> content,
        int page,
        int size,
        long totalElements,
        int totalPages
) {

    // Từ Page của Spring Data; page trả về bắt đầu từ 1
    public static <T> PageResponse<T> from(Page<T> page) {
        return from(page, page.getContent());
    }

    // Giữ thông tin phân trang của page, nội dung đã map sẵn
    public static <T> PageResponse<T> from(Page<?> page, List<T> content) {
        return new PageResponse<>(content, page.getNumber() + 1, page.getSize(),
                page.getTotalElements(), page.getTotalPages());
    }
}
