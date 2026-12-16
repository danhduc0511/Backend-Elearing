package vn.elearning.backend_elearing.course.service.impl;

import vn.elearning.backend_elearing.config.CacheNames;
import org.springframework.cache.annotation.CacheEvict;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;
import vn.elearning.backend_elearing.course.dto.request.CreateChapterRequest;
import vn.elearning.backend_elearing.course.dto.request.UpdateChapterRequest;
import vn.elearning.backend_elearing.course.dto.response.ChapterLessonsResponse;
import vn.elearning.backend_elearing.course.dto.response.ChapterResponse;
import vn.elearning.backend_elearing.course.dto.response.LessonResponse;
import vn.elearning.backend_elearing.course.dto.response.UpdateChapterResponse;
import vn.elearning.backend_elearing.course.entity.Chapter;
import vn.elearning.backend_elearing.course.entity.Course;
import vn.elearning.backend_elearing.course.entity.Lesson;
import vn.elearning.backend_elearing.course.repository.ChapterRepository;
import vn.elearning.backend_elearing.course.repository.CourseRepository;
import vn.elearning.backend_elearing.course.repository.LessonRepository;
import vn.elearning.backend_elearing.course.service.ChapterService;
import vn.elearning.backend_elearing.user.entity.User;
import vn.elearning.backend_elearing.user.enums.UserRole;
import vn.elearning.backend_elearing.user.enums.UserStatus;
import vn.elearning.backend_elearing.user.repository.UserRepository;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ChapterServiceImpl implements ChapterService {
    private final ChapterRepository chapterRepository;
    private final CourseRepository courseRepository;
    private final LessonRepository lessonRepository;
    private final UserRepository userRepository;

    @Override
    @Transactional
    @CacheEvict(cacheNames = {CacheNames.COURSE_LIST, CacheNames.COURSE_DETAIL}, allEntries = true)
    public ChapterResponse createChapter(CreateChapterRequest request) {
        // Kiểm tra khóa học có tồn tại trong hệ thống không
        Course course = courseRepository.findById(request.courseId())
                .orElseThrow(() -> new AppException(ErrorCode.COURSE_NOT_FOUND));

        // Tự động tính orderIndex tiếp theo: đếm số chương hiện có + 1
        int orderIndex = (int) chapterRepository.countByCourseId(course.getId()) + 1;

        Chapter chapter = Chapter.builder()
                .chapterName(request.title().strip())
                .description(request.description())
                .orderIndex(orderIndex)
                .course(course)
                .build();

        Chapter savedChapter = chapterRepository.save(chapter);
        return ChapterResponse.builder()
                .id(savedChapter.getId())
                .orderIndex(orderIndex)
                .chapterName(savedChapter.getChapterName())
                .description(savedChapter.getDescription())
                .build();
    }

    @Override
    @Transactional
    @CacheEvict(cacheNames = {CacheNames.COURSE_LIST, CacheNames.COURSE_DETAIL}, allEntries = true)
    public UpdateChapterResponse updateChapter(UpdateChapterRequest request) {
        User teacher = currentActiveTeacher();

        Chapter chapter = chapterRepository.findById(request.chapterId())
                .orElseThrow(() -> new AppException(ErrorCode.CHAPTER_NOT_FOUND));
        if (!teacher.getId().equals(chapter.getCourse().getTeacher().getId())) {
            throw new AppException(ErrorCode.FORBIDDEN);
        }

        if (request.title() != null) {
            chapter.setChapterName(request.title().strip());
        }

        if (request.description() != null) {
            chapter.setDescription(request.description());
        }

        Chapter savedChapter = chapterRepository.save(chapter);
        return UpdateChapterResponse.builder()
                .id(savedChapter.getId())
                .title(savedChapter.getChapterName())
                .description(savedChapter.getDescription())
                .createdAt(savedChapter.getCreatedAt())
                .updatedAt(savedChapter.getUpdatedAt())
                .build();
    }

    @Override
    @CacheEvict(cacheNames = {CacheNames.COURSE_LIST, CacheNames.COURSE_DETAIL}, allEntries = true)
    public void deleteChapter(Long chapterId) {
        Chapter chapter = chapterRepository.findById(chapterId)
                .orElseThrow(() -> new AppException(ErrorCode.CHAPTER_NOT_FOUND));

        chapterRepository.delete(chapter);
    }

    // Giảng viên chủ khóa lấy chương kèm bài học (mọi trạng thái khóa học)
    @Override
    @Transactional(readOnly = true)
    public List<ChapterLessonsResponse> getChaptersWithLessons(Long courseId, Long userId) {
        // 1. Khóa học phải tồn tại và thuộc giảng viên đang đăng nhập
        Course course = courseRepository.findById(courseId)
                .orElseThrow(() -> new AppException(ErrorCode.COURSE_NOT_FOUND));
        if (!course.getTeacher().getId().equals(userId)) {
            throw new AppException(ErrorCode.FORBIDDEN);
        }

        // 2. Lấy chương theo thứ tự
        List<Chapter> chapters = chapterRepository.findByCourse_IdOrderByOrderIndexAsc(courseId);
        if (chapters.isEmpty()) {
            return List.of();
        }

        // 3. Lấy bài học của mọi chương trong một query rồi gom theo chương
        List<Long> chapterIds = chapters.stream().map(Chapter::getId).toList();
        Map<Long, List<LessonResponse>> lessonsByChapter = lessonRepository
                .findByChapter_IdInOrderByOrderIndexAsc(chapterIds).stream()
                .collect(Collectors.groupingBy(
                        lesson -> lesson.getChapter().getId(),
                        Collectors.mapping(this::toLessonResponse, Collectors.toList())));

        // 4. Ghép chương với bài học, chương chưa có bài học trả danh sách rỗng
        return chapters.stream()
                .map(chapter -> ChapterLessonsResponse.builder()
                        .id(String.valueOf(chapter.getId()))
                        .title(chapter.getChapterName())
                        .orderIndex(chapter.getOrderIndex())
                        .lessons(lessonsByChapter.getOrDefault(chapter.getId(), List.of()))
                        .build())
                .toList();
    }

    // Map bài học sang DTO tóm tắt (chỉ trường cần để chọn bài học)
    private LessonResponse toLessonResponse(Lesson lesson) {
        return LessonResponse.builder()
                .id(String.valueOf(lesson.getId()))
                .name(lesson.getLessonName())
                .orderIndex(lesson.getOrderIndex())
                .lessonType(lesson.getLessonType())
                .build();
    }

    // Lấy giáo viên đang đăng nhập: chưa đăng nhập -> 401, không phải TEACHER ACTIVE -> 403
    private User currentActiveTeacher() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || auth instanceof AnonymousAuthenticationToken) {
            throw new AppException(ErrorCode.UNAUTHENTICATED);
        }
        User user = findUser(auth)
                .orElseThrow(() -> new AppException(ErrorCode.USER_NOT_FOUND));
        if (user.getRole() != UserRole.TEACHER || user.getStatus() != UserStatus.ACTIVE) {
            throw new AppException(ErrorCode.FORBIDDEN);
        }
        return user;
    }

    // JWT: subject là userId; còn lại: name là email
    private Optional<User> findUser(Authentication auth) {
        if (auth.getPrincipal() instanceof Jwt jwt) {
            try {
                return userRepository.findById(Long.valueOf(jwt.getSubject()));
            } catch (NumberFormatException exception) {
                throw new AppException(ErrorCode.UNAUTHENTICATED);
            }
        }
        return userRepository.findUserByEmail(auth.getName());
    }
}
