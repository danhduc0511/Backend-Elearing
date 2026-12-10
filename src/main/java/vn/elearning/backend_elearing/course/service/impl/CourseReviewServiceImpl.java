package vn.elearning.backend_elearing.course.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;
import vn.elearning.backend_elearing.course.dto.response.CourseReviewResponse;
import vn.elearning.backend_elearing.course.entity.Course;
import vn.elearning.backend_elearing.course.entity.CourseReview;
import vn.elearning.backend_elearing.course.enums.CourseStaus;
import vn.elearning.backend_elearing.course.enums.ReviewAction;
import vn.elearning.backend_elearing.course.repository.CourseRepository;
import vn.elearning.backend_elearing.course.repository.CourseReviewRepository;
import vn.elearning.backend_elearing.course.repository.LessonRepository;
import vn.elearning.backend_elearing.course.service.CourseReviewService;

import java.util.Set;

@Service
@RequiredArgsConstructor
public class CourseReviewServiceImpl implements CourseReviewService {

    // Trạng thái được phép gửi duyệt
    private static final Set<CourseStaus> SUBMITTABLE = Set.of(CourseStaus.DRAFT, CourseStaus.UNPUBLISHED);

    private final CourseRepository courseRepository;
    private final CourseReviewRepository courseReviewRepository;
    private final LessonRepository lessonRepository;

    @Override
    @Transactional
    public CourseReviewResponse submitForReview(Long courseId, Long teacherId) {
        Course course = findOwnedCourse(courseId, teacherId);

        if (!SUBMITTABLE.contains(course.getCourseStaus())) {
            throw new AppException(ErrorCode.COURSE_REVIEW_INVALID_STATUS);
        }
        if (lessonRepository.countByChapter_Course_Id(courseId) == 0) {
            throw new AppException(ErrorCode.COURSE_REVIEW_NO_LESSON);
        }

        course.setCourseStaus(CourseStaus.PENDING);
        courseRepository.save(course);

        CourseReview review = courseReviewRepository.save(CourseReview.builder()
                .course(course)
                .actor(course.getTeacher())
                .action(ReviewAction.SUBMIT)
                .build());
        return CourseReviewResponse.from(review);
    }

    @Override
    @Transactional(readOnly = true)
    public CourseReviewResponse getLatestReview(Long courseId, Long teacherId) {
        findOwnedCourse(courseId, teacherId);
        return courseReviewRepository.findFirstByCourse_IdOrderByCreatedAtDescIdDesc(courseId)
                .map(CourseReviewResponse::from)
                .orElse(null);
    }

    // Khóa phải tồn tại và thuộc giảng viên đang đăng nhập
    private Course findOwnedCourse(Long courseId, Long teacherId) {
        Course course = courseRepository.findById(courseId)
                .orElseThrow(() -> new AppException(ErrorCode.COURSE_NOT_FOUND));
        if (!course.getTeacher().getId().equals(teacherId)) {
            throw new AppException(ErrorCode.FORBIDDEN);
        }
        return course;
    }
}
