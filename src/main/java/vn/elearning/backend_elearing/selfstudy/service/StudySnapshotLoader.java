package vn.elearning.backend_elearing.selfstudy.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import vn.elearning.backend_elearing.course.entity.Course;
import vn.elearning.backend_elearing.course.entity.Enrollment;
import vn.elearning.backend_elearing.course.entity.Lesson;
import vn.elearning.backend_elearing.course.entity.LessonProgress;
import vn.elearning.backend_elearing.course.enums.EnrollmentStatus;
import vn.elearning.backend_elearing.course.repository.EnrollmentRepository;
import vn.elearning.backend_elearing.course.repository.LessonProgressRepository;
import vn.elearning.backend_elearing.course.repository.LessonRepository;
import vn.elearning.backend_elearing.exercises.enums.ExerciseStatus;
import vn.elearning.backend_elearing.exercises.enums.GradingStatus;
import vn.elearning.backend_elearing.exercises.enums.SubmissionStatus;
import vn.elearning.backend_elearing.exercises.repository.ExerciseRepository;
import vn.elearning.backend_elearing.exercises.repository.ExerciseSubmissionRepository;
import vn.elearning.backend_elearing.selfstudy.entity.StudyGoal;
import vn.elearning.backend_elearing.selfstudy.repository.StudyGoalRepository;
import vn.elearning.backend_elearing.selfstudy.service.model.Attempt;
import vn.elearning.backend_elearing.selfstudy.service.model.ExerciseInfo;
import vn.elearning.backend_elearing.selfstudy.service.model.LessonInfo;
import vn.elearning.backend_elearing.selfstudy.service.model.ProgressInfo;
import vn.elearning.backend_elearing.selfstudy.service.model.StudySnapshot;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

// Nạp dữ liệu học tập của học viên trong các khóa đã đăng ký (đang học hoặc đã học xong)
@Component
@RequiredArgsConstructor
public class StudySnapshotLoader {

    public static final Set<EnrollmentStatus> ENROLLED = Set.of(EnrollmentStatus.ACTIVE, EnrollmentStatus.COMPLETED);

    private final EnrollmentRepository enrollmentRepository;
    private final StudyGoalRepository studyGoalRepository;
    private final LessonRepository lessonRepository;
    private final ExerciseRepository exerciseRepository;
    private final ExerciseSubmissionRepository submissionRepository;
    private final LessonProgressRepository lessonProgressRepository;
    private final Clock clock;

    public StudySnapshot load(Long userId) {
        Instant now = clock.instant();
        LocalDate today = LocalDate.now(clock);
        StudyGoal goal = studyGoalRepository.findByUserId(userId).orElse(null);

        Map<Long, String> courseTitles = new LinkedHashMap<>();
        List<Enrollment> enrollments = enrollmentRepository.findWithCourseByUserAndStatusIn(userId, ENROLLED);
        for (Enrollment e : enrollments) {
            Course c = e.getCourseId();
            courseTitles.putIfAbsent(c.getId(), c.getTitle());
        }
        List<Long> activeCourseIds = enrollments.stream()
                .filter(e -> e.getStatus() == EnrollmentStatus.ACTIVE)
                .map(e -> e.getCourseId().getId())
                .distinct()
                .toList();
        if (courseTitles.isEmpty()) {
            return new StudySnapshot(userId, today, now, clock.getZone(), goal, courseTitles, activeCourseIds,
                    List.of(), List.of(), List.of(), Map.of());
        }
        Set<Long> courseIds = courseTitles.keySet();

        List<LessonInfo> lessons = lessonRepository.findOrderedByCourseIds(courseIds).stream()
                .map(StudySnapshotLoader::lessonInfo)
                .toList();
        List<ExerciseInfo> exercises = exerciseRepository
                .findWithLessonByCourseIds(courseIds, ExerciseStatus.PUBLISHED).stream()
                .map(e -> new ExerciseInfo(e.getId(), e.getLesson().getId(), e.getExerciseType()))
                .toList();
        List<Attempt> attempts = submissionRepository
                .findGradedAttempts(userId, courseIds, SubmissionStatus.COMPLETED, GradingStatus.GRADED).stream()
                .map(r -> new Attempt(r.getExerciseId(), r.getLessonId(), r.getExerciseType(),
                        r.getScore(), r.getMaxScore(), r.getSubmittedAt()))
                .toList();
        Map<Long, ProgressInfo> progress = new HashMap<>();
        for (LessonProgress p : lessonProgressRepository.findByUserInCourses(userId, courseIds)) {
            progress.put(p.getLesson().getId(), new ProgressInfo(p.getLesson().getId(),
                    Boolean.TRUE.equals(p.getIsCompleted()), p.getCompletedAt(), p.getUpdatedAt()));
        }
        return new StudySnapshot(userId, today, now, clock.getZone(), goal, courseTitles, activeCourseIds,
                lessons, exercises, attempts, progress);
    }

    private static LessonInfo lessonInfo(Lesson l) {
        return new LessonInfo(l.getId(), l.getLessonName(), l.getChapter().getCourse().getId(),
                l.getChapter().getId(), l.getChapter().getChapterName());
    }
}
