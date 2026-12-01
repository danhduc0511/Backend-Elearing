package vn.elearning.backend_elearing.comon.util;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

// Tiện ích bóc tách public_id và loại file từ URL Cloudinary (DB chỉ lưu secure_url)
public final class CloudinaryUtils {

    // Chỉ xử lý file nằm trong thư mục của ứng dụng, tránh xóa nhầm file ngoài
    private static final String APP_FOLDER_PREFIX = "elearing/";

    // https://res.cloudinary.com/<cloud>/<image|video>/upload/[transformations/]v<version>/<public_id>.<ext>[?query]
    private static final Pattern CLOUDINARY_URL_PATTERN = Pattern.compile(
            "^https?://res\\.cloudinary\\.com/[^/]+/(image|video)/upload/(?:[^/]+/)*?v\\d+/(.+?)(?:\\.[A-Za-z0-9]+)?(?:\\?.*)?$");

    private CloudinaryUtils() {
    }

    // Trả về public_id (không có đuôi mở rộng), hoặc null nếu URL không phải file của ứng dụng
    public static String extractPublicId(String url) {
        Matcher matcher = matchAppFile(url);
        return matcher != null ? matcher.group(2) : null;
    }

    // Trả về loại file ("image" hoặc "video"), hoặc null nếu URL không phải file của ứng dụng
    public static String extractResourceType(String url) {
        Matcher matcher = matchAppFile(url);
        return matcher != null ? matcher.group(1) : null;
    }

    private static Matcher matchAppFile(String url) {
        // 1. URL rỗng thì không có gì để bóc tách
        if (url == null || url.isBlank()) {
            return null;
        }

        // 2. Khớp regex để lấy loại file và public_id
        Matcher matcher = CLOUDINARY_URL_PATTERN.matcher(url.trim());
        if (!matcher.matches()) {
            return null;
        }

        // 3. Chỉ chấp nhận file trong thư mục của ứng dụng
        return matcher.group(2).startsWith(APP_FOLDER_PREFIX) ? matcher : null;
    }
}
