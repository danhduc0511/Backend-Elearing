package vn.elearning.backend_elearing.course.service.impl;

import lombok.RequiredArgsConstructor;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;
import vn.elearning.backend_elearing.course.dto.request.CreateCourseRequest;
import vn.elearning.backend_elearing.course.dto.response.CreateCourseResponse;
import vn.elearning.backend_elearing.course.entity.Category;
import vn.elearning.backend_elearing.course.entity.Course;
import vn.elearning.backend_elearing.course.enums.CourseStaus;
import vn.elearning.backend_elearing.course.repository.CategoryRepository;
import vn.elearning.backend_elearing.course.repository.CourseRepository;
import vn.elearning.backend_elearing.course.service.CourseService;
import vn.elearning.backend_elearing.user.entity.User;
import vn.elearning.backend_elearing.user.enums.UserRole;
import vn.elearning.backend_elearing.user.enums.UserStatus;
import vn.elearning.backend_elearing.user.repository.UserRepository;

import java.text.Normalizer;
import java.util.Locale;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class CourseServiceImpl implements CourseService {
    private static final int MAX_SLUG_PREFIX_LENGTH = 222;

    private final CourseRepository courseRepository;
    private final UserRepository userRepository;
    private final CategoryRepository categoryRepository;

    @Override
    @Transactional
    public CreateCourseResponse createCourse(CreateCourseRequest request, String actorEmail) {
        User teacher = requireActiveTeacher(actorEmail);
        Category category = categoryRepository.findById(request.categoryId())
                .orElseThrow(() -> new AppException(ErrorCode.CATEGORY_NOT_FOUND));

        Course course = Course.builder()
                .title(request.title().strip())
                .slug(generateSlug(request.title()))
                .description(request.description())
                .price(request.price())
                .durationHours("0")
                .courseLevel(request.courseLevel())
                .courseType(request.courseType())
                .courseStaus(CourseStaus.DRAFT)
                .thumbnailUrl(request.thumbnailUrl())
                .teacher(teacher)
                .category(category)
                .build();

        try {
            return toCreateCourseResponse(courseRepository.saveAndFlush(course));
        } catch (DataIntegrityViolationException exception) {
            for (Throwable cause = exception; cause != null; cause = cause.getCause()) {
                if (cause instanceof ConstraintViolationException violation
                        && "uk_courses_slug".equals(violation.getConstraintName())) {
                    throw new AppException(ErrorCode.COURSE_SLUG_CONFLICT);
                }
            }
            throw exception;
        }
    }

    private User requireActiveTeacher(String actorEmail) {
        if (actorEmail == null || actorEmail.isBlank()) {
            throw new AppException(ErrorCode.UNAUTHENTICATED);
        }
        User teacher = userRepository.findUserByEmail(actorEmail)
                .orElseThrow(() -> new AppException(ErrorCode.UNAUTHENTICATED));
        if (teacher.getStatus() != UserStatus.ACTIVE || teacher.getRole() != UserRole.TEACHER) {
            throw new AppException(ErrorCode.FORBIDDEN);
        }
        return teacher;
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

    private CreateCourseResponse toCreateCourseResponse(Course course) {
        return CreateCourseResponse.builder()
                .id(course.getId())
                .title(course.getTitle())
                .slug(course.getSlug())
                .description(course.getDescription())
                .price(course.getPrice())
                .durationHours(course.getDurationHours())
                .courseLevel(course.getCourseLevel())
                .courseType(course.getCourseType())
                .thumbnailUrl(course.getThumbnailUrl())
                .courseStaus(course.getCourseStaus())
                .teacherId(course.getTeacher().getId())
                .categoryId(course.getCategory().getId())
                .build();
    }
}
