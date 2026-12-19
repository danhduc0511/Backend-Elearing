package vn.elearning.backend_elearing.analytics.support;

import vn.elearning.backend_elearing.comon.dto.PageResponse;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;

import java.util.List;

// Phân trang cho query SQL thuần: page từ 1, size tối đa 50
public final class StatsPaging {

    public static final int MAX_SIZE = 50;

    private StatsPaging() {
    }

    public static void check(int page, int size) {
        if (page <= 0 || size <= 0 || size > MAX_SIZE) {
            throw new AppException(ErrorCode.INVALID_REQUEST);
        }
    }

    public static long offset(int page, int size) {
        return (long) (page - 1) * size;
    }

    public static <T> PageResponse<T> page(List<T> content, int page, int size, long total) {
        return new PageResponse<>(content, page, size, total, (int) ((total + size - 1) / size));
    }
}
