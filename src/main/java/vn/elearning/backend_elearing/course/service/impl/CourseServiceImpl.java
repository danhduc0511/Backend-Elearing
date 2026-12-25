package vn.elearning.backend_elearing.course.service.impl;

import vn.elearning.backend_elearing.config.CacheNames;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.elearning.backend_elearing.comon.dto.PageResponse;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;
import vn.elearning.backend_elearing.comon.service.FileService;
import vn.elearning.backend_elearing.course.dto.request.CreateCourseRequest;
import vn.elearning.backend_elearing.course.dto.request.UpdateCourseRequest;
import vn.elearning.backend_elearing.course.dto.response.ChapterDetailResponse;
import vn.elearning.backend_elearing.course.dto.response.ChapterResponse;
import vn.elearning.backend_elearing.course.dto.response.CourseDetailResponse;
import vn.elearning.backend_elearing.course.dto.response.CreateCourseResponse;
import vn.elearning.backend_elearing.course.dto.response.LessonResponse;
import vn.elearning.backend_elearing.course.dto.response.TeacherCourseSummaryResponse;
import vn.elearning.backend_elearing.course.entity.Category;
import vn.elearning.backend_elearing.course.entity.Chapter;
import vn.elearning.backend_elearing.course.entity.Course;
import vn.elearning.backend_elearing.course.enums.CourseStaus;
import vn.elearning.backend_elearing.course.repository.CategoryRepository;
import vn.elearning.backend_elearing.course.repository.ChapterRepository;
import vn.elearning.backend_elearing.course.repository.CourseRepository;
import vn.elearning.backend_elearing.course.repository.EnrollmentRepository;
import vn.elearning.backend_elearing.course.repository.LessonRepository;
import vn.elearning.backend_elearing.course.service.CourseRatingService;
import vn.elearning.backend_elearing.course.service.CourseService;
import vn.elearning.backend_elearing.user.entity.User;
import vn.elearning.backend_elearing.user.enums.UserRole;
import vn.elearning.backend_elearing.user.enums.UserStatus;
import vn.elearning.backend_elearing.user.repository.UserRepository;

import java.text.Normalizer;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class CourseServiceImpl implements CourseService {
    private static final int MAX_SLUG_PREFIX_LENGTH = 222;
    private static final Set<String> SORT_FIELDS = Set.of("id", "title", "price", "createdAt");
    // Chức năng đánh giá (review) chưa triển khai nên tạm trả điểm cố định

    private final CourseRepository courseRepository;
    private final UserRepository userRepository;
    private final CategoryRepository categoryRepository;
    private final ChapterRepository chapterRepository;
    private final LessonRepository lessonRepository;
    private final EnrollmentRepository enrollmentRepository;
    private final FileService fileService;
    private final CourseRatingService courseRatingService;

    @Override
    @Transactional
    public CreateCourseResponse createCourse(CreateCourseRequest request, Long userId) {
        User teacher = userRepository.findById(userId).
                orElseThrow(() -> new AppException(ErrorCode.USER_NOT_FOUND));
        // Chỉ giáo viên đang hoạt động mới được tạo khóa học
        if (teacher.getRole() != UserRole.TEACHER || teacher.getStatus() != UserStatus.ACTIVE) {
            throw new AppException(ErrorCode.FORBIDDEN);
        }
        Category category = categoryRepository.findById(request.categoryId())
                .orElseThrow(() -> new AppException(ErrorCode.CATEGORY_NOT_FOUND));

        String title = request.title().strip();
        Course course = Course.builder()
                .title(title)
                .slug(generateSlug(title))
                .description(request.description())
                .prerequisites(cleanItems(request.prerequisites()))
                .whatYouWillLearn(cleanItems(request.whatYouWillLearn()))
                .price(request.price())
                .durationHours(0)
                .courseLevel(request.courseLevel())
                .courseType(request.courseType())
                .courseStaus(CourseStaus.DRAFT)
                .thumbnailUrl(request.thumbnailUrl())
                .teacher(teacher)
                .category(category)
                .build();

        Course savedCourse = courseRepository.save(course);
        return toResponse(savedCourse);
    }

    @Override
    @Transactional
    @CacheEvict(cacheNames = {CacheNames.COURSE_LIST, CacheNames.COURSE_DETAIL}, allEntries = true)
    public CourseDetailResponse updateCourse(Long courseId, UpdateCourseRequest request, Long userId) {

        Course course = courseRepository.findById(courseId)
                .orElseThrow(() -> new AppException(ErrorCode.COURSE_NOT_FOUND));

        if (!course.getTeacher().getId().equals(userId)) {
            throw new AppException(ErrorCode.FORBIDDEN);
        }

        if (request.categoryId() != null) {
            Category category = categoryRepository.findById(request.categoryId())
                    .orElseThrow(() -> new AppException(ErrorCode.CATEGORY_NOT_FOUND));

            course.setCategory(category);
        }

        if (request.title() != null) {
            course.setTitle(request.title().strip());
        }

        if (request.description() != null) {
            course.setDescription(request.description());
        }

        if (request.prerequisites() != null) {
            course.setPrerequisites(cleanItems(request.prerequisites()));
        }

        if (request.whatYouWillLearn() != null) {
            course.setWhatYouWillLearn(cleanItems(request.whatYouWillLearn()));
        }

        if (request.price() != null) {
            course.setPrice(request.price());
        }

        if (request.courseLevel() != null) {
            course.setCourseLevel(request.courseLevel());
        }

        if (request.courseType() != null) {
            course.setCourseType(request.courseType());
        }

        // Nếu có cập nhật ảnh bìa mới
        if (request.thumbnailUrl() != null) {
            String newThumbnailUrl = request.thumbnailUrl().trim();
            String oldThumbnailUrl = course.getThumbnailUrl();

            // Nếu khóa học đã có ảnh cũ và ảnh mới khác ảnh cũ -> Tự động dọn dẹp ảnh cũ trên Cloudinary
            if (oldThumbnailUrl != null && !oldThumbnailUrl.isBlank() && !oldThumbnailUrl.equals(newThumbnailUrl)) {
                fileService.deleteByUrl(oldThumbnailUrl);
            }
            course.setThumbnailUrl(newThumbnailUrl);
        }

        Course savedCourse = courseRepository.save(course);
        return toCourseDetailResponse(savedCourse);
    }

    @Override
    @Transactional
    @CacheEvict(cacheNames = {CacheNames.COURSE_LIST, CacheNames.COURSE_DETAIL}, allEntries = true)
    public String softDeleteCourse(Long courseId, Long userId) {

        Course course = courseRepository.findById(courseId)
                .orElseThrow(() -> new AppException(ErrorCode.COURSE_NOT_FOUND));

        if (!course.getTeacher().getId().equals(userId)) {
            throw new AppException(ErrorCode.FORBIDDEN);
        }

        course.setCourseStaus(CourseStaus.UNPUBLISHED);
        courseRepository.save(course);

        return "Ẩn khóa học thành công";
    }

    @Override
    @Transactional(readOnly = true)
    @Cacheable(cacheNames = CacheNames.COURSE_LIST, key = "#page + ':' + #size + ':' + #sortBy + ':' + #direction?.toLowerCase()")
    public PageResponse<CourseDetailResponse> getAllCourse(
            int page, int size, String sortBy, String direction) {
        Pageable pageable = buildPageable(page, size, sortBy, direction);

        Page<Course> page0 = courseRepository.findByCourseStaus(CourseStaus.PUBLISHED, pageable);
        // Điểm đánh giá của cả trang trong 1 truy vấn
        Map<Long, CourseRatingService.Stats> stats = courseRatingService.getStats(
                page0.getContent().stream().map(Course::getId).toList());
        Page<CourseDetailResponse> courses = page0
                .map(course -> toCourseDetailResponse(course, null, stats.get(course.getId())));

        return new PageResponse<>(
                courses.getContent(),
                courses.getNumber() + 1,
                courses.getSize(),
                courses.getTotalElements(),
                courses.getTotalPages()
        );
    }

    @Override
    @Transactional(readOnly = true)
    @Cacheable(cacheNames = CacheNames.COURSE_DETAIL, key = "#slug")
    public CourseDetailResponse getCourseBySlug(String slug) {
        Course course = courseRepository
                .findBySlugAndCourseStaus(slug, CourseStaus.PUBLISHED)
                .orElseThrow(() -> new AppException(ErrorCode.COURSE_NOT_FOUND));

        return toCourseDetailResponse(course, lessonsByChapter(course.getId()),
                courseRatingService.getStats(List.of(course.getId())).get(course.getId()));
    }

    @Override
    @Transactional(readOnly = true)
    public CourseDetailResponse getMyCourse(Long courseId, Long userId) {
        Course course = courseRepository.findById(courseId)
                .orElseThrow(() -> new AppException(ErrorCode.COURSE_NOT_FOUND));
        if (!course.isTaughtBy(userId)) {
            throw new AppException(ErrorCode.FORBIDDEN);
        }

        return toCourseDetailResponse(course, lessonsByChapter(courseId),
                courseRatingService.getStats(List.of(courseId)).get(courseId));
    }

    // Bài học của khóa, nhóm theo chương, giữ thứ tự chương → bài
    private Map<Long, List<LessonResponse>> lessonsByChapter(Long courseId) {
        return lessonRepository.findOrderedByCourseIds(List.of(courseId)).stream()
                .collect(Collectors.groupingBy(
                        lesson -> lesson.getChapter().getId(),
                        Collectors.mapping(lesson -> LessonResponse.builder()
                                .id(String.valueOf(lesson.getId()))
                                .name(lesson.getLessonName())
                                .orderIndex(lesson.getOrderIndex())
                                .lessonType(lesson.getLessonType())
                                .durationSeconds(lesson.getDurationSeconds())
                                .isFree(lesson.getIsFree())
                                .build(), Collectors.toList())));
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<TeacherCourseSummaryResponse> getMyCourses(
            Long userId, int page, int size, String sortBy, String direction) {
        // 1. Kiểm tra tham số phân trang/sắp xếp
        Pageable pageable = buildPageable(page, size, sortBy, direction);

        // 2. Lấy các khóa học do giảng viên tạo (mọi trạng thái)
        Page<Course> courses = courseRepository.findByTeacherId(userId, pageable);
        List<Long> courseIds = courses.getContent().stream().map(Course::getId).toList();

        // 3. Đếm số chương, số bài học, số học viên cho các khóa trong trang (mỗi loại 1 query)
        Map<Long, Long> chapterCounts = courseIds.isEmpty()
                ? Map.of() : toCountMap(chapterRepository.countGroupByCourseIds(courseIds));
        Map<Long, Long> lessonCounts = courseIds.isEmpty()
                ? Map.of() : toCountMap(lessonRepository.countGroupByCourseIds(courseIds));
        Map<Long, Long> studentCounts = courseIds.isEmpty()
                ? Map.of() : toCountMap(enrollmentRepository.countGroupByCourseIds(courseIds));
        Map<Long, CourseRatingService.Stats> ratingStats = courseRatingService.getStats(courseIds);

        // 4. Map sang DTO rút gọn và trả về dạng phân trang
        Page<TeacherCourseSummaryResponse> result = courses.map(course -> TeacherCourseSummaryResponse.builder()
                .id(course.getId())
                .title(course.getTitle())
                .slug(course.getSlug())
                .thumbnailUrl(course.getThumbnailUrl())
                .status(course.getCourseStaus())
                .category(course.getCategory().getTitle())
                .updatedAt(course.getUpdatedAt())
                .chaptersCount(chapterCounts.getOrDefault(course.getId(), 0L))
                .lessonCount(lessonCounts.getOrDefault(course.getId(), 0L))
                .studentCount(studentCounts.getOrDefault(course.getId(), 0L))
                .rating(ratingStats.containsKey(course.getId()) ? ratingStats.get(course.getId()).average() : null)
                .ratingCount(ratingStats.containsKey(course.getId()) ? ratingStats.get(course.getId()).count() : 0L)
                .build());

        return new PageResponse<>(
                result.getContent(),
                result.getNumber() + 1,
                result.getSize(),
                result.getTotalElements(),
                result.getTotalPages()
        );
    }

    private Pageable buildPageable(int page, int size, String sortBy, String direction) {
        if (page <= 0 || size <= 0
                || sortBy == null || !SORT_FIELDS.contains(sortBy)
                || (!"asc".equalsIgnoreCase(direction) && !"desc".equalsIgnoreCase(direction))) {
            throw new AppException(ErrorCode.INVALID_REQUEST);
        }

        Sort sort = "asc".equalsIgnoreCase(direction)
                ? Sort.by(sortBy).ascending()
                : Sort.by(sortBy).descending();
        return PageRequest.of(page - 1, size, sort);
    }

    // Chuyển kết quả query đếm [courseId, count] thành Map courseId -> count
    private Map<Long, Long> toCountMap(List<Object[]> rows) {
        return rows.stream().collect(Collectors.toMap(
                row -> (Long) row[0],
                row -> (Long) row[1]));
    }


    // Gọn khoảng trắng và bỏ ý trống trong danh sách giảng viên nhập
    private static List<String> cleanItems(List<String> items) {
        if (items == null) {
            return List.of();
        }
        return items.stream()
                .filter(Objects::nonNull)
                .map(item -> item.strip().replaceAll("\\s+", " "))
                .filter(item -> !item.isEmpty())
                .toList();
    }

    private String generateSlug(String title) {
        String prefix = Normalizer.normalize(title.toLowerCase(Locale.ROOT), Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "")
                .replace('đ', 'd')
                .replaceAll("[^a-z0-9]+", "-")
                .replaceAll("^-+|-+$", "");

        if (prefix.isEmpty()) {
            prefix = "course";
        }
        if (prefix.length() > MAX_SLUG_PREFIX_LENGTH) {
            prefix = prefix.substring(0, MAX_SLUG_PREFIX_LENGTH).replaceAll("-+$", "");
        }

        return prefix + "-" + UUID.randomUUID().toString().replace("-", "");
    }

    private CourseDetailResponse toCourseDetailResponse(Course course) {
        return toCourseDetailResponse(course, null,
                courseRatingService.getStats(List.of(course.getId())).get(course.getId()));
    }

    // lessonsByChapter = null: không kèm bài học (danh sách khóa, tạo khóa); rating = null: chưa có đánh giá
    private CourseDetailResponse toCourseDetailResponse(
            Course course, Map<Long, List<LessonResponse>> lessonsByChapter, CourseRatingService.Stats rating) {
        List<ChapterResponse> chapters = (course.getChapters() !=null)
                ?course.getChapters().stream()
                .sorted(Comparator.comparingInt(Chapter::getOrderIndex)
                        .thenComparing(Chapter::getId))
                .map( chapter -> ChapterResponse.builder()
                        .id(chapter.getId())
                        .chapterName(chapter.getChapterName())
                        .description(chapter.getDescription())
                        .orderIndex(chapter.getOrderIndex())
                        .lessons(lessonsByChapter == null ? null
                                : lessonsByChapter.getOrDefault(chapter.getId(), List.of()))
                        .build())
                .toList() : List.of();
        return CourseDetailResponse.builder()
                .id(course.getId())
                .title(course.getTitle())
                .slug(course.getSlug())
                .description(course.getDescription())
                .prerequisites(course.getPrerequisites())
                .whatYouWillLearn(course.getWhatYouWillLearn())
                .price(course.getPrice())
                .durationHours(course.getDurationHours())
                .courseLevel(course.getCourseLevel())
                .courseType(course.getCourseType())
                .thumbnailUrl(course.getThumbnailUrl())
                .courseStaus(course.getCourseStaus())
                .chapters(chapters)
                .teacherId(course.getTeacher().getId())
                .categoryId(course.getCategory().getId())
                .categoryName(course.getCategory().getTitle())
                .ratingAverage(rating == null ? null : rating.average())
                .ratingCount(rating == null ? 0L : rating.count())
                .build();
    }

    private CreateCourseResponse toResponse(Course course) {
        return CreateCourseResponse.builder()
                .id(course.getId())
                .title(course.getTitle())
                .slug(course.getSlug())
                .description(course.getDescription())
                .prerequisites(course.getPrerequisites())
                .whatYouWillLearn(course.getWhatYouWillLearn())
                .price(course.getPrice())
                .durationHours(String.valueOf(course.getDurationHours()))
                .courseLevel(course.getCourseLevel())
                .courseType(course.getCourseType())
                .thumbnailUrl(course.getThumbnailUrl())
                .courseStaus(course.getCourseStaus())
                .teacherId(course.getTeacher().getId())
                .categoryId(course.getCategory().getId())
                .build();
    }
}
