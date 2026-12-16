package vn.elearning.backend_elearing.comon.util;

import jakarta.servlet.http.HttpServletRequest;

/** Lấy IP người gọi, dùng chung cho nhật ký hoạt động và log request. */
public final class ClientIp {

    private ClientIp() {
    }

    // Sau proxy thì IP thật là địa chỉ đầu tiên trong X-Forwarded-For
    public static String of(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].strip();
        }
        return request.getRemoteAddr();
    }
}
