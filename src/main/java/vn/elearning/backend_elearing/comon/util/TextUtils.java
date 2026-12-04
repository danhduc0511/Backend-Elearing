package vn.elearning.backend_elearing.comon.util;

public final class TextUtils {

    private TextUtils() {
    }

    // Trim chuỗi, rỗng hoặc chỉ có khoảng trắng thì trả null
    public static String stripToNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.strip();
    }
}
