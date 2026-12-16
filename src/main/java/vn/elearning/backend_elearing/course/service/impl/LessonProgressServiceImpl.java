package vn.elearning.backend_elearing.course.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;
import vn.elearning.backend_elearing.course.dto.response.CourseProgressResponse;
import vn.elearning.backend_elearing.course.dto.request.UpdateProgressRequest;
import vn.elearning.backend_elearing.course.entity.Course;
import vn.elearning.backend_elearing.course.entity.Lesson;
import vn.elearning.backend_elearing.course.entity.Enrollment;
import vn.elearning.backend_elearing.course.entity.LessonProgress;
import vn.elearning.backend_elearing.course.enums.EnrollmentStatus;
import vn.elearning.backend_elearing.course.repository.CourseRepository;
import vn.elearning.backend_elearing.course.repository.EnrollmentRepository;
import vn.elearning.backend_elearing.course.repository.LessonProgressRepository;
import vn.elearning.backend_elearing.course.repository.LessonRepository;
import vn.elearning.backend_elearing.course.service.LessonProgressService;
import vn.elearning.backend_elearing.user.entity.User;
import vn.elearning.backend_elearing.user.repository.UserRepository;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;

@Service
@RequiredArgsConstructor
public class LessonProgressServiceImpl implements LessonProgressService {

    private final LessonProgressRepository lessonProgressRepository;
    private final LessonRepository lessonRepository;
    private final UserRepository userRepository;
    private final EnrollmentRepository enrollmentRepository;
    private final CourseRepository courseRepository;
    private final Clock clock;

    //Call khi : pause video , next Lesson , complete Lesson
    @Override
    @Transactional
    public void upsertProgress(Long userId, Long lessonId, UpdateProgressRequest request) {
        //1.Lấy lesson cần update
        Lesson lesson = lessonRepository.findById(lessonId)
                .orElseThrow(() -> new AppException(ErrorCode.LESSON_NOT_FOUND));
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new AppException(ErrorCode.USER_NOT_FOUND));
        long courseId = lesson.getChapter().getCourse().getId();
        // Chỉ học viên đã đăng ký khóa học mới được lưu tiến độ
        Enrollment enrollment = enrollmentRepository.findByUserIdAndCourseId(userId, courseId)
                .orElseThrow(() -> new AppException(ErrorCode.FORBIDDEN));
        //2. Áp dụng Upsert pattern: Tìm thấy thì sửa, chưa có thì tạo mới
        LessonProgress lessonProgress = lessonProgressRepository.findByUserIdAndLessonId(userId, lessonId)
                .orElseGet(() -> LessonProgress.builder()
                        .lesson(lesson)
                        .user(user)
                        .build());
        lessonProgress.setWatchedSeconds(request.watchedSeconds());
        //2.1 : Nếu bài học đã từng hoàn thành trước đó thì luôn giữ trạng thái hoàn thành
        lessonProgress.setIsCompleted(request.isCompleted() || lessonProgress.getIsCompleted());
        //2.2 : Ghi thời điểm hoàn thành lần đầu (dòng thời gian hành trình học tập)
        if (lessonProgress.getIsCompleted() && lessonProgress.getCompletedAt() == null) {
            lessonProgress.setCompletedAt(clock.instant());
        }
        lessonProgressRepository.save(lessonProgress);
        //3. Tự động kiểm tra nếu hoàn thành 100% thì cập nhật trạng thái Enrollment sang COMPLETED
        long totalLessons = lessonRepository.countByChapter_Course_Id(courseId);
        long completedLessons = lessonProgressRepository.countCompletedLessons(userId, courseId);
        if (totalLessons > 0 && totalLessons == completedLessons) {
            if (enrollment.getStatus() == EnrollmentStatus.ACTIVE) {
                enrollment.setStatus(EnrollmentStatus.COMPLETED);
                enrollmentRepository.save(enrollment);
            }
        }

    }

    @Override
    @Transactional(readOnly = true)
    public CourseProgressResponse getCourseProgress(Long userId, Long courseId) {
        //1.Kiểm tra khóa học tồn tại
        Course course = courseRepository.findById(courseId)
                .orElseThrow(() -> new AppException(ErrorCode.COURSE_NOT_FOUND));

        // 2. Đếm tổng số bài học và số bài học đã hoàn thành
        long totalLessons = lessonRepository.countByChapter_Course_Id(courseId);
        long completedLessons = lessonProgressRepository.countCompletedLessons(userId, courseId);

        // 3. Tính tỷ lệ % hoàn thành bằng BigDecimal
        BigDecimal percent = BigDecimal.ZERO;
        if (totalLessons > 0) {
            percent = BigDecimal.valueOf(completedLessons)
                    .multiply(BigDecimal.valueOf(100))
                    .divide(BigDecimal.valueOf(totalLessons), 1, RoundingMode.HALF_UP);
        }
        boolean isCompleted = totalLessons > 0 && completedLessons == totalLessons;

        //  // 4. Đóng gói kết quả trả về
        return CourseProgressResponse.builder()
                .courseId(courseId)
                .totalLessons(totalLessons)
                .completedLessons(completedLessons)
                .progress(percent.doubleValue())
                .isCompleted(isCompleted)
                .completedLessonIds(lessonProgressRepository.findCompletedLessonIds(userId, courseId))
                .build();
    }




}
