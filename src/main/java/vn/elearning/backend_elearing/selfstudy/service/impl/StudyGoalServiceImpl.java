package vn.elearning.backend_elearing.selfstudy.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;
import vn.elearning.backend_elearing.course.entity.Course;
import vn.elearning.backend_elearing.course.entity.Enrollment;
import vn.elearning.backend_elearing.course.enums.EnrollmentStatus;
import vn.elearning.backend_elearing.course.repository.EnrollmentRepository;
import vn.elearning.backend_elearing.course.repository.LessonProgressRepository;
import vn.elearning.backend_elearing.course.repository.LessonRepository;
import vn.elearning.backend_elearing.selfstudy.dto.request.UpdateGoalRequest;
import vn.elearning.backend_elearing.selfstudy.dto.response.GoalResponse;
import vn.elearning.backend_elearing.selfstudy.dto.response.GoalResponse.CourseProgress;
import vn.elearning.backend_elearing.selfstudy.entity.StudyGoal;
import vn.elearning.backend_elearing.selfstudy.entity.StudyGoalCourse;
import vn.elearning.backend_elearing.selfstudy.repository.StudyGoalRepository;
import vn.elearning.backend_elearing.selfstudy.service.GoalPlan;
import vn.elearning.backend_elearing.selfstudy.service.StudyGoalService;

import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class StudyGoalServiceImpl implements StudyGoalService {

    // Khóa còn tính là đã đăng ký: đang học hoặc đã học xong, bỏ khóa đã hủy
    private static final Set<EnrollmentStatus> ENROLLED = Set.of(EnrollmentStatus.ACTIVE, EnrollmentStatus.COMPLETED);

    private final StudyGoalRepository studyGoalRepository;
    private final EnrollmentRepository enrollmentRepository;
    private final LessonRepository lessonRepository;
    private final LessonProgressRepository lessonProgressRepository;
    private final Clock clock;

    @Override
    @Transactional(readOnly = true)
    public GoalResponse getGoal(Long userId) {
        return studyGoalRepository.findByUserId(userId)
                .map(goal -> toResponse(goal, progressOf(userId, courseIdsOf(goal), enrolledCourses(userId))))
                .orElseGet(StudyGoalServiceImpl::defaultResponse);
    }

    @Override
    @Transactional
    public GoalResponse updateGoal(Long userId, UpdateGoalRequest request) {
        Map<Long, Course> enrolled = enrolledCourses(userId);
        List<Long> courseIds = request.courseIds();
        if (new HashSet<>(courseIds).size() != courseIds.size()
                || courseIds.size() > StudyGoal.MAX_COURSES
                || !enrolled.keySet().containsAll(courseIds)) {
            throw new AppException(ErrorCode.GOAL_COURSE_INVALID);
        }
        List<CourseProgress> progress = progressOf(userId, courseIds, enrolled);
        LocalDate today = LocalDate.now(clock);

        StudyGoal goal = studyGoalRepository.findByUserId(userId)
                .orElseGet(() -> StudyGoal.builder().userId(userId).build());
        // Kế hoạch tính lại từ hôm nay khi mới đặt, đổi tập khóa hoặc đổi ngày đích
        boolean resetPlan = goal.getId() == null
                || !Set.copyOf(courseIdsOf(goal)).equals(Set.copyOf(courseIds))
                || !Objects.equals(goal.getTargetDate(), request.targetDate());
        if (resetPlan) {
            goal.setPlanStartDate(today);
            goal.setPlanStartCompleted(sumCompleted(progress));
        }
        goal.setSkillName(request.skillName().trim());
        goal.setTargetDate(request.targetDate());
        goal.setDailyLimit(request.dailyLimit());
        goal.getCourses().clear();
        for (int i = 0; i < courseIds.size(); i++) {
            goal.getCourses().add(new StudyGoalCourse(courseIds.get(i), i));
        }
        return toResponse(studyGoalRepository.save(goal), progress);
    }

    // Khóa đã đăng ký (chưa hủy) theo id
    private Map<Long, Course> enrolledCourses(Long userId) {
        return enrollmentRepository.findWithCourseByUserAndStatusIn(userId, ENROLLED).stream()
                .map(Enrollment::getCourseId)
                .collect(Collectors.toMap(Course::getId, Function.identity(), (a, b) -> a));
    }

    private static List<Long> courseIdsOf(StudyGoal goal) {
        return goal.getCourses().stream().map(StudyGoalCourse::getCourseId).toList();
    }

    // Tiến độ từng khóa theo thứ tự cho trước; khóa đã hủy đăng ký thì bỏ qua
    private List<CourseProgress> progressOf(Long userId, List<Long> courseIds, Map<Long, Course> enrolled) {
        List<Long> ids = courseIds.stream().filter(enrolled::containsKey).toList();
        if (ids.isEmpty()) {
            return List.of();
        }
        Map<Long, Integer> totals = new HashMap<>();
        for (Object[] row : lessonRepository.countGroupByCourseIds(ids)) {
            totals.put((Long) row[0], ((Number) row[1]).intValue());
        }
        List<CourseProgress> result = new ArrayList<>();
        for (Long id : ids) {
            int completed = (int) lessonProgressRepository.countCompletedLessons(userId, id);
            result.add(new CourseProgress(id, enrolled.get(id).getTitle(), completed, totals.getOrDefault(id, 0)));
        }
        return result;
    }

    private static int sumCompleted(List<CourseProgress> progress) {
        return progress.stream().mapToInt(CourseProgress::completedLessons).sum();
    }

    private GoalResponse toResponse(StudyGoal goal, List<CourseProgress> progress) {
        int completed = sumCompleted(progress);
        int total = progress.stream().mapToInt(CourseProgress::totalLessons).sum();
        return GoalResponse.builder()
                .skillName(goal.getSkillName())
                .targetDate(goal.getTargetDate())
                .dailyLimit(goal.getDailyLimit())
                .courses(progress)
                .progressPercent(GoalPlan.percent(completed, total))
                .completedLessons(completed)
                .totalLessons(total)
                .expectedLessons(GoalPlan.expectedLessons(goal.getPlanStartDate(), goal.getPlanStartCompleted(),
                        goal.getTargetDate(), total, LocalDate.now(clock)))
                .build();
    }

    private static GoalResponse defaultResponse() {
        return GoalResponse.builder()
                .dailyLimit(StudyGoal.DEFAULT_DAILY_LIMIT)
                .courses(List.of())
                .build();
    }
}
