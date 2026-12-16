package vn.elearning.backend_elearing.comon.util;

import jakarta.servlet.http.HttpServletRequest;

/** Lấy IP người gọi, dùng chung cho nhật ký hoạt động, log request và giới hạn request. */
public final class ClientIp {

    private ClientIp() {
    }

    // Sau proxy thì IP thật là địa chỉ đầu tiên trong X-Forwarded-For
    public static String of(HttpServletRequest request) {
        return of(request, true);
    }

    // trustForwardedFor = false: bỏ qua X-Forwarded-For vì client tự đặt được header này
    public static String of(HttpServletRequest request, boolean trustForwardedFor) {
        if (trustForwardedFor) {
            String forwarded = request.getHeader("X-Forwarded-For");
            if (forwarded != null && !forwarded.isBlank()) {
                return forwarded.split(",")[0].strip();
            }
        }
        return request.getRemoteAddr();
    }
}
