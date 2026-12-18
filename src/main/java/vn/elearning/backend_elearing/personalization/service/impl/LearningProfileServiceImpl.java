package vn.elearning.backend_elearing.personalization.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;
import vn.elearning.backend_elearing.course.entity.Course;
import vn.elearning.backend_elearing.course.entity.Enrollment;
import vn.elearning.backend_elearing.course.enums.EnrollmentStatus;
import vn.elearning.backend_elearing.course.repository.EnrollmentRepository;
import vn.elearning.backend_elearing.personalization.dto.request.UpdateLearningProfileRequest;
import vn.elearning.backend_elearing.personalization.dto.response.LearningProfileResponse;
import vn.elearning.backend_elearing.personalization.dto.response.LearningProfileResponse.CourseItem;
import vn.elearning.backend_elearing.personalization.entity.LearningProfile;
import vn.elearning.backend_elearing.personalization.repository.LearningAdviceRepository;
import vn.elearning.backend_elearing.personalization.repository.LearningProfileRepository;
import vn.elearning.backend_elearing.personalization.service.LearningProfileService;
import vn.elearning.backend_elearing.user.entity.User;
import vn.elearning.backend_elearing.user.repository.UserRepository;

import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class LearningProfileServiceImpl implements LearningProfileService {

    private final LearningProfileRepository learningProfileRepository;
    private final LearningAdviceRepository learningAdviceRepository;
    private final EnrollmentRepository enrollmentRepository;
    private final UserRepository userRepository;

    @Override
    @Transactional(readOnly = true)
    public LearningProfileResponse getProfile(Long userId) {
        return learningProfileRepository.findByUser_Id(userId)
                .map(profile -> toResponse(profile, activeCourses(userId)))
                .orElseGet(LearningProfileServiceImpl::defaultResponse);
    }

    @Override
    @Transactional
    public LearningProfileResponse updateProfile(Long userId, UpdateLearningProfileRequest request) {
        List<Course> active = activeCourses(userId);
        Set<Course> focus = loadFocusCourses(request.courseIds(), active);

        LearningProfile profile = learningProfileRepository.findByUser_Id(userId)
                .orElseGet(() -> newProfile(userId));
        profile.setTargetLevel(request.targetLevel());
        profile.setWeeklyLessonGoal(request.weeklyLessonGoal());
        // Lời khuyên chung tính theo khóa tập trung, đổi phạm vi thì bản đã lưu không còn đúng
        if (!idsOf(profile.getFocusCourses()).equals(idsOf(focus))) {
            learningAdviceRepository.deleteGeneralByUser(userId);
        }
        profile.getFocusCourses().clear();
        profile.getFocusCourses().addAll(focus);

        return toResponse(learningProfileRepository.save(profile), active);
    }

    // Khóa đang học (đăng ký ACTIVE), theo thứ tự đăng ký
    private List<Course> activeCourses(Long userId) {
        return enrollmentRepository.findWithCourseByUser(userId, EnrollmentStatus.ACTIVE).stream()
                .map(Enrollment::getCourseId)
                .toList();
    }

    // Mọi id phải là khóa đang học, sai một id thì từ chối cả yêu cầu
    private static Set<Course> loadFocusCourses(Collection<Long> ids, List<Course> active) {
        Map<Long, Course> byId = active.stream().collect(Collectors.toMap(Course::getId, Function.identity()));
        if (!byId.keySet().containsAll(ids)) {
            throw new AppException(ErrorCode.PROFILE_COURSE_INVALID);
        }
        return ids.stream().map(byId::get).collect(Collectors.toCollection(HashSet::new));
    }

    private static Set<Long> idsOf(Collection<Course> courses) {
        return courses.stream().map(Course::getId).collect(Collectors.toSet());
    }

    private LearningProfile newProfile(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new AppException(ErrorCode.USER_NOT_FOUND));
        return LearningProfile.builder().user(user).build();
    }

    // Chỉ trả khóa còn đang học, theo thứ tự đăng ký; khóa đã hủy đăng ký thì bỏ qua
    private static LearningProfileResponse toResponse(LearningProfile profile, List<Course> active) {
        Set<Long> focusIds = idsOf(profile.getFocusCourses());
        List<CourseItem> courses = active.stream()
                .filter(c -> focusIds.contains(c.getId()))
                .map(c -> new CourseItem(c.getId(), c.getTitle()))
                .toList();
        return LearningProfileResponse.builder()
                .targetLevel(profile.getTargetLevel())
                .weeklyLessonGoal(profile.getWeeklyLessonGoal())
                .courses(courses)
                .isDefault(false)
                .build();
    }

    private static LearningProfileResponse defaultResponse() {
        return LearningProfileResponse.builder()
                .targetLevel(LearningProfile.DEFAULT_LEVEL)
                .weeklyLessonGoal(LearningProfile.DEFAULT_WEEKLY_GOAL)
                .courses(List.of())
                .isDefault(true)
                .build();
    }
}
