package vn.elearning.backend_elearing.course.service.impl;

import vn.elearning.backend_elearing.config.CacheNames;
import org.springframework.cache.annotation.CacheEvict;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;
import vn.elearning.backend_elearing.comon.service.FileService;
import vn.elearning.backend_elearing.course.dto.request.CreateLessonRequest;
import vn.elearning.backend_elearing.course.dto.request.UpdateLessonRequest;
import vn.elearning.backend_elearing.course.dto.response.CreateLessonResponse;
import vn.elearning.backend_elearing.course.dto.response.LessonDetailResponse;
import vn.elearning.backend_elearing.course.entity.Chapter;
import vn.elearning.backend_elearing.course.entity.Lesson;
import vn.elearning.backend_elearing.course.repository.ChapterRepository;
import vn.elearning.backend_elearing.course.repository.LessonRepository;
import vn.elearning.backend_elearing.course.service.LessonService;
import vn.elearning.backend_elearing.course.entity.Course;
import vn.elearning.backend_elearing.course.enums.CourseStaus;
import vn.elearning.backend_elearing.course.enums.EnrollmentStatus;
import vn.elearning.backend_elearing.course.repository.EnrollmentRepository;
import vn.elearning.backend_elearing.notification.dto.NotificationParams;
import vn.elearning.backend_elearing.notification.enums.NotificationType;
import vn.elearning.backend_elearing.notification.event.NotificationPublisher;
import vn.elearning.backend_elearing.user.enums.UserRole;
import vn.elearning.backend_elearing.user.repository.UserRepository;

import java.util.HashMap;
import java.util.List;
import java.util.Map;


@RequiredArgsConstructor
@Service
public class LessonServiceImpl implements LessonService {
    private final LessonRepository lessonRepository;
    private final ChapterRepository chapterRepository;
    private final FileService fileService;
    private final EnrollmentRepository enrollmentRepository;
    private final NotificationPublisher notificationPublisher;
    private final UserRepository userRepository;
    @Override
    @CacheEvict(cacheNames = {CacheNames.COURSE_LIST, CacheNames.COURSE_DETAIL}, allEntries = true)
    @Transactional
    public CreateLessonResponse createLesson(CreateLessonRequest request, Long userId) {
        Chapter chapter = chapterRepository.findById(request.chapterId())
                .orElseThrow(() -> new AppException(ErrorCode.CHAPTER_NOT_FOUND));
        Course course = chapter.getCourse();
        if (!course.getTeacher().getId().equals(userId)) {
            throw new AppException(ErrorCode.FORBIDDEN);
        }
        int order = (int)lessonRepository.countByChapterId(request.chapterId()) + 1;
        Lesson lesson = Lesson.builder()
                .chapter(chapter)
                .lessonName(request.title())
                .description(request.description())
                .lessonType(request.lessonType())
                .videoKey(request.videoKey())
                .durationSeconds(request.durationSecond() != null ? request.durationSecond() : 0)
                .orderIndex(order)
                .markdownContent(request.markdownContent())
                .isFree(request.isFreePreview()!=null ? request.isFreePreview() : false)
                .chapter(chapter)
                .build();
        Lesson savedLesson = lessonRepository.save(lesson);
        notifyStudents(course, savedLesson);
        return toCreateLessonResponse(savedLesson);
    }

    @Override
    @Transactional(readOnly = true)
    public List<LessonDetailResponse> getAllLessonByChapterId(Long chapterId, Long userId) {
        List<Lesson> lessons = lessonRepository.findByChapterId(chapterId);
        if (lessons.isEmpty()) {
            return List.of();
        }
        // Các bài cùng chương thuộc cùng một khóa nên chỉ kiểm tra quyền một lần
        boolean courseAccess = hasCourseAccess(lessons.getFirst().getChapter().getCourse(), userId);
        return lessons.stream()
                .map(lesson -> toLessonDetailResponse(lesson, courseAccess))
                .toList();
    }

    @Override
    @Transactional
    @CacheEvict(cacheNames = {CacheNames.COURSE_LIST, CacheNames.COURSE_DETAIL}, allEntries = true)
    public LessonDetailResponse updateLesson(UpdateLessonRequest request, Long userId) {
        //1. Lấy bài học cần cập nhật
        Lesson lesson = lessonRepository.findById(request.lessonId())
                .orElseThrow(() -> new AppException(ErrorCode.LESSON_NOT_FOUND));

        //1.1. Chỉ giảng viên sở hữu khóa học chứa bài học mới được cập nhật
        if (!lesson.getChapter().getCourse().getTeacher().getId().equals(userId)) {
            throw new AppException(ErrorCode.FORBIDDEN);
        }

        //2. Cập nhật thông tin bài học(Null = không cập nhật)
        if (request.title() != null) {
            lesson.setLessonName(request.title().strip());
        }
        if (request.description() != null) {
            lesson.setDescription(request.description());
        }
        // Nếu có cập nhật video mới
        if (request.videoKey() != null) {
            String newVideoUrl = request.videoKey().trim();
            String oldVideoUrl = lesson.getVideoKey();

            // Nếu bài học đã có video cũ và video mới khác video cũ -> Tự động dọn dẹp video cũ trên Cloudinary
            if (oldVideoUrl != null && !oldVideoUrl.isBlank() && !oldVideoUrl.equals(newVideoUrl)) {
                fileService.deleteByUrl(oldVideoUrl);
            }
            lesson.setVideoKey(newVideoUrl);
        }
        if (request.lessonType() != null) {
            lesson.setLessonType(request.lessonType());
        }
        if (request.durationSecond() != null) {
            lesson.setDurationSeconds(request.durationSecond());
        }
        if (request.isFreePreview() != null) {
            lesson.setIsFree(request.isFreePreview());
        }
        if (request.markdownContent() != null) {
            lesson.setMarkdownContent(request.markdownContent());
        }

        //3.Lưu lại vào CSDL
        Lesson savedLesson = lessonRepository.save(lesson);
        //4. Map sang LessonDetailResponse
        return toLessonDetailResponse(savedLesson, true);
    }

    @Override
    @Transactional(readOnly = true)
    public LessonDetailResponse getLessonById(Long lessonId, Long userId) {
        //1. Lấy Lesson cần tìm
        Lesson lesson = lessonRepository.findWithCourseById(lessonId)
                .orElseThrow(() -> new AppException(ErrorCode.LESSON_NOT_FOUND));
        //2. Map sang LessonDetail, ẩn video và nội dung chữ nếu người gọi không có quyền xem
        return toLessonDetailResponse(lesson, hasCourseAccess(lesson.getChapter().getCourse(), userId));
    }

    @Override
    @Transactional(readOnly = true)
    public Lesson getViewableLesson(Long lessonId, Long userId) {
        Lesson lesson = lessonRepository.findWithCourseById(lessonId)
                .orElseThrow(() -> new AppException(ErrorCode.LESSON_NOT_FOUND));
        if (!canView(lesson, hasCourseAccess(lesson.getChapter().getCourse(), userId))) {
            throw new AppException(ErrorCode.FORBIDDEN);
        }
        return lesson;
    }

    @Override
    @CacheEvict(cacheNames = {CacheNames.COURSE_LIST, CacheNames.COURSE_DETAIL}, allEntries = true)
    @Transactional
    public void deleteLesson(Long lessonId, Long userId) {
        Lesson lesson = lessonRepository.findWithCourseById(lessonId)
                .orElseThrow(() -> new AppException(ErrorCode.LESSON_NOT_FOUND));
        if (!canManage(lesson.getChapter().getCourse(), userId)) {
            throw new AppException(ErrorCode.FORBIDDEN);
        }
        lessonRepository.delete(lesson);
    }
    private CreateLessonResponse toCreateLessonResponse(Lesson lesson) {
        return CreateLessonResponse.builder()
                .id(lesson.getId().toString())
                .name(lesson.getLessonName())
                .isFree(lesson.getIsFree())
                .lessonType(lesson.getLessonType())
                .isCompleted(false)
                .build();
    }

    // Giảng viên chủ khóa hoặc admin
    private boolean canManage(Course course, Long userId) {
        return course.getTeacher().getId().equals(userId)
                || userRepository.findById(userId)
                .filter(user -> user.getRole() == UserRole.ADMIN)
                .isPresent();
    }

    // Người quản lý khóa, hoặc học viên có ghi danh chưa bị hủy
    private boolean hasCourseAccess(Course course, Long userId) {
        return canManage(course, userId)
                || enrollmentRepository.findByUserIdAndCourseId(userId, course.getId())
                .filter(enrollment -> enrollment.getStatus() != EnrollmentStatus.CANCELLED)
                .isPresent();
    }

    // Có quyền với khóa, hoặc bài học thử
    private boolean canView(Lesson lesson, boolean courseAccess) {
        return courseAccess || Boolean.TRUE.equals(lesson.getIsFree());
    }

    private LessonDetailResponse toLessonDetailResponse(Lesson lesson, boolean courseAccess) {
        boolean canAccess = canView(lesson, courseAccess);
        return LessonDetailResponse.builder()
                .id(lesson.getId().toString())
                .name(lesson.getLessonName())
                .description(lesson.getDescription())
                .markdownContent(canAccess ? lesson.getMarkdownContent() : null)
                .videoKey(canAccess ? lesson.getVideoKey() : null)
                .isFree(lesson.getIsFree())
                .canAccess(canAccess)
                .lessonType(lesson.getLessonType())
                .isCompleted(false)
                .build();
    }



    // Gửi sau commit qua NotificationPublisher; khóa chưa xuất bản thì chưa có ai cần báo
    private void notifyStudents(Course course, Lesson lesson) {
        if (course.getCourseStaus() != CourseStaus.PUBLISHED) {
            return;
        }
        List<Long> studentIds = enrollmentRepository.findUserIdsByCourseAndStatus(course.getId(), EnrollmentStatus.ACTIVE);
        if (studentIds.isEmpty()) {
            return;
        }
        Map<String, String> params = new HashMap<>();
        params.put(NotificationParams.COURSE_ID, String.valueOf(course.getId()));
        params.put(NotificationParams.COURSE_TITLE, course.getTitle());
        params.put(NotificationParams.LESSON_ID, String.valueOf(lesson.getId()));
        params.put(NotificationParams.LESSON_NAME, lesson.getLessonName());
        for (Long studentId : studentIds) {
            notificationPublisher.publish(NotificationType.LESSON_ADDED, studentId, params);
        }
    }
}
