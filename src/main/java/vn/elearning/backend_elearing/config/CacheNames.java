package vn.elearning.backend_elearing.config;

// Tên các vùng cache trên Redis; key thực tế có dạng elearning:<tên>::<key>
public final class CacheNames {
    // Danh sách khóa học đã xuất bản (trang chủ), key: page:size:sortBy:direction
    public static final String COURSE_LIST = "courses:list";
    // Chi tiết khóa học đã xuất bản, key: slug
    public static final String COURSE_DETAIL = "courses:detail";
    // Toàn bộ danh mục (dropdown), key: all
    public static final String CATEGORIES = "categories";

    private CacheNames() {
    }
}
