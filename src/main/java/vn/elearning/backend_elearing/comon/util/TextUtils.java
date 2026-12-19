package vn.elearning.backend_elearing.comon.util;

import java.util.Locale;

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

    // Mẫu LIKE cho từ khóa: viết thường, escape %, _ và ! bằng '!' (khớp ESCAPE '!' trong query); trống thì "%"
    public static String likePattern(String keyword) {
        String value = stripToNull(keyword);
        if (value == null) {
            return "%";
        }
        String escaped = value.toLowerCase(Locale.ROOT)
                .replace("!", "!!")
                .replace("%", "!%")
                .replace("_", "!_");
        return "%" + escaped + "%";
    }
}
