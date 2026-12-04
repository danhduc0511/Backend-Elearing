package vn.elearning.backend_elearing.exercises.service;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;

import java.util.Set;

// Kiểm tra tham số phân trang (page bắt đầu từ 1) và dựng Pageable; sai thì INVALID_REQUEST
public final class PagingRules {

    public static final int NO_MAX_SIZE = Integer.MAX_VALUE;

    private PagingRules() {
    }

    // Có sắp xếp: sortBy phải thuộc allowedFields, direction là asc/desc
    public static Pageable pageable(int page, int size, int maxSize, String sortBy, String direction,
                                    Set<String> allowedFields) {
        checkPage(page, size, maxSize);
        if (sortBy == null || !allowedFields.contains(sortBy)
                || (!"asc".equalsIgnoreCase(direction) && !"desc".equalsIgnoreCase(direction))) {
            throw new AppException(ErrorCode.INVALID_REQUEST);
        }
        Sort sort = "asc".equalsIgnoreCase(direction) ? Sort.by(sortBy).ascending() : Sort.by(sortBy).descending();
        return PageRequest.of(page - 1, size, sort);
    }

    // Sắp xếp cố định do service chọn
    public static Pageable pageable(int page, int size, Sort sort) {
        checkPage(page, size, NO_MAX_SIZE);
        return PageRequest.of(page - 1, size, sort);
    }

    private static void checkPage(int page, int size, int maxSize) {
        if (page <= 0 || size <= 0 || size > maxSize) {
            throw new AppException(ErrorCode.INVALID_REQUEST);
        }
    }
}
