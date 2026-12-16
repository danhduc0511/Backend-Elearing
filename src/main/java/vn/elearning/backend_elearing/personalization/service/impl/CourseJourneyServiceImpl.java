package vn.elearning.backend_elearing.personalization.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;
import vn.elearning.backend_elearing.course.entity.Course;
import vn.elearning.backend_elearing.course.entity.Enrollment;
import vn.elearning.backend_elearing.course.repository.CourseRepository;
import vn.elearning.backend_elearing.course.repository.EnrollmentRepository;
import vn.elearning.backend_elearing.exercises.entity.Exercise;
import vn.elearning.backend_elearing.personalization.dto.response.JourneyResponse;
import vn.elearning.backend_elearing.personalization.service.JourneyBuilder;
import vn.elearning.backend_elearing.personalization.service.JourneyBuilder.ExercisePass;
import vn.elearning.backend_elearing.personalization.service.JourneyBuilder.LessonRef;
import vn.elearning.backend_elearing.personalization.service.JourneyBuilder.SkipPass;
import vn.elearning.backend_elearing.course.entity.Lesson;
import vn.elearning.backend_elearing.course.entity.LessonProgress;
import vn.elearning.backend_elearing.course.repository.LessonProgressRepository;
import vn.elearning.backend_elearing.course.repository.LessonRepository;
import vn.elearning.backend_elearing.document.repository.LessonDocumentRepository;
import vn.elearning.backend_elearing.exercises.enums.ExerciseStatus;
import vn.elearning.backend_elearing.exercises.enums.SubmissionStatus;
import vn.elearning.backend_elearing.exercises.repository.ExerciseRepository;
import vn.elearning.backend_elearing.exercises.repository.ExerciseSubmissionRepository;
import vn.elearning.backend_elearing.personalization.dto.response.LessonResourcesResponse;
import vn.elearning.backend_elearing.personalization.dto.response.LessonResourcesResponse.Content;
import vn.elearning.backend_elearing.personalization.dto.response.LessonResourcesResponse.DocumentItem;
import vn.elearning.backend_elearing.personalization.dto.response.LessonResourcesResponse.ExerciseItem;
import vn.elearning.backend_elearing.personalization.dto.response.LessonResourcesResponse.SkipTestInfo;
import vn.elearning.backend_elearing.personalization.dto.response.RoadmapResponse;
import vn.elearning.backend_elearing.personalization.dto.response.RoadmapResponse.ChapterItem;
import vn.elearning.backend_elearing.personalization.dto.response.RoadmapResponse.LessonItem;
import vn.elearning.backend_elearing.personalization.service.CourseJourneyService;
import vn.elearning.backend_elearing.personalization.service.PersonalizationService;
import vn.elearning.backend_elearing.personalization.service.RoadmapRules;
import vn.elearning.backend_elearing.personalization.service.RoadmapRules.Attempt;
import vn.elearning.backend_elearing.personalization.service.RoadmapRules.ExerciseSummary;
import vn.elearning.backend_elearing.skiptests.entity.SkipTest;
import vn.elearning.backend_elearing.skiptests.enums.SkipTestStatus;
import vn.elearning.backend_elearing.skiptests.repository.SkipTestRepository;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class CourseJourneyServiceImpl implements CourseJourneyService {

    private final PersonalizationService personalizationService;
    private final LessonRepository lessonRepository;
    private final LessonProgressRepository lessonProgressRepository;
    private final LessonDocumentRepository lessonDocumentRepository;
    private final ExerciseRepository exerciseRepository;
    private final ExerciseSubmissionRepository exerciseSubmissionRepository;
    private final SkipTestRepository skipTestRepository;
    private final CourseRepository courseRepository;
    private final EnrollmentRepository enrollmentRepository;

    static final int MAX_JOURNEY_EVENTS = 100;

    @Override
    @Transactional(readOnly = true)
    public LessonResourcesResponse getLessonResources(Long userId, Long courseId, Long lessonId) {
        // Lộ trình đã kiểm tra khóa tồn tại và đã ghi danh; trạng thái bài lấy đúng như trên lối đi
        RoadmapResponse roadmap = personalizationService.getRoadmap(userId, courseId);
        ChapterItem chapter = roadmap.chapters().stream()
                .filter(c -> c.lessons().stream().anyMatch(l -> l.lessonId().equals(lessonId)))
                .findFirst()
                .orElseThrow(() -> new AppException(ErrorCode.LESSON_NOT_FOUND));
        LessonItem item = chapter.lessons().stream()
                .filter(l -> l.lessonId().equals(lessonId))
                .findFirst()
                .orElseThrow();

        Lesson lesson = lessonRepository.findById(lessonId)
                .orElseThrow(() -> new AppException(ErrorCode.LESSON_NOT_FOUND));
        LessonProgress progress = lessonProgressRepository.findByUserIdAndLessonId(userId, lessonId).orElse(null);

        return LessonResourcesResponse.builder()
                .lessonId(lessonId)
                .lessonName(item.lessonName())
                .chapterId(chapter.chapterId())
                .chapterName(chapter.chapterName())
                .status(item.status())
                .content(content(lesson, progress))
                .skipTest(skipTest(userId, lessonId, item.skipTestAvailable()))
                .documents(lessonDocumentRepository.findByLesson_IdOrderByCreatedAtAscIdAsc(lessonId).stream()
                        .map(d -> new DocumentItem(d.getId(), d.getTitle(), d.getFileType(), d.getFileSize()))
                        .toList())
                .exercises(exercises(userId, courseId, lessonId))
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public JourneyResponse getJourney(Long userId, Long courseId, int limit) {
        Course course = courseRepository.findById(courseId)
                .orElseThrow(() -> new AppException(ErrorCode.COURSE_NOT_FOUND));
        Enrollment enrollment = enrollmentRepository.findByUserIdAndCourseId(userId, courseId)
                .orElseThrow(() -> new AppException(ErrorCode.PERSONALIZATION_NOT_ENROLLED));

        List<LessonRef> lessons = lessonRepository.findOrderedByCourseIds(List.of(courseId)).stream()
                .map(l -> new LessonRef(l.getId(), l.getLessonName(),
                        l.getChapter().getId(), l.getChapter().getChapterName()))
                .toList();
        // Dữ liệu cũ thiếu completed_at thì lấy lần cập nhật cuối
        Map<Long, Instant> completions = new HashMap<>();
        lessonProgressRepository.findByUserInCourses(userId, List.of(courseId)).stream()
                .filter(p -> Boolean.TRUE.equals(p.getIsCompleted()))
                .forEach(p -> completions.put(p.getLesson().getId(),
                        p.getCompletedAt() != null ? p.getCompletedAt() : p.getUpdatedAt()));

        return JourneyBuilder.build(course.getTitle(), enrollment.getCreatedAt(), lessons, completions,
                exercisePasses(userId, courseId), skipPasses(userId, courseId),
                Math.min(Math.max(limit, 1), MAX_JOURNEY_EVENTS));
    }

    // Lượt đạt đầu tiên của mỗi bài tập đã xuất bản (nộp lại không tạo mốc mới)
    private List<ExercisePass> exercisePasses(Long userId, Long courseId) {
        Map<Long, List<Attempt>> attempts = exerciseSubmissionRepository
                .findAttemptsInCourse(userId, courseId, SubmissionStatus.COMPLETED).stream()
                .map(r -> new Attempt(r.getExerciseId(), r.getGradingStatus(), r.getScore(), r.getMaxScore(),
                        r.getSubmittedAt()))
                .collect(Collectors.groupingBy(Attempt::exerciseId));
        if (attempts.isEmpty()) {
            return List.of();
        }
        List<ExercisePass> passes = new ArrayList<>();
        for (Exercise e : exerciseRepository.findWithLessonByCourseIds(List.of(courseId), ExerciseStatus.PUBLISHED)) {
            RoadmapRules.summarize(attempts.getOrDefault(e.getId(), List.of())).firstPassed()
                    .ifPresent(a -> passes.add(new ExercisePass(e.getId(), e.getLesson().getId(), e.getTitle(),
                            a.score(), a.maxScore(), a.submittedAt())));
        }
        return passes;
    }

    // Lượt kiểm tra vượt đạt đầu tiên của mỗi bài
    private List<SkipPass> skipPasses(Long userId, Long courseId) {
        Map<Long, SkipPass> first = new LinkedHashMap<>();
        for (SkipTest s : skipTestRepository.findInCourseByStatus(userId, courseId, SkipTestStatus.PASSED)) {
            first.putIfAbsent(s.getLesson().getId(), new SkipPass(s.getLesson().getId(), s.getCorrectCount(),
                    s.getTotalQuestions(), s.getSubmittedAt()));
        }
        return List.copyOf(first.values());
    }

    private static Content content(Lesson lesson, LessonProgress progress) {
        int watched = progress == null || progress.getWatchedSeconds() == null ? 0 : progress.getWatchedSeconds();
        boolean completed = progress != null && Boolean.TRUE.equals(progress.getIsCompleted());
        return new Content(lesson.getLessonType(), lesson.getDurationSeconds(), watched,
                RoadmapRules.watchedPercent(lesson.getLessonType(), lesson.getDurationSeconds(), watched),
                completed, completed ? progress.getCompletedAt() : null);
    }

    private SkipTestInfo skipTest(Long userId, Long lessonId, boolean available) {
        SkipTest passed = skipTestRepository
                .findFirstByUser_IdAndLesson_IdAndStatusOrderByStartedAtDesc(userId, lessonId, SkipTestStatus.PASSED)
                .orElse(null);
        if (passed == null) {
            return new SkipTestInfo(available, false, null, null, null);
        }
        return new SkipTestInfo(available, true, passed.getCorrectCount(), passed.getTotalQuestions(),
                passed.getSubmittedAt());
    }

    // Bài tập đã xuất bản của bài, gộp lượt nộp của người học
    private List<ExerciseItem> exercises(Long userId, Long courseId, Long lessonId) {
        var exercises = exerciseRepository.findByLesson_IdAndStatusOrderByIdAsc(lessonId, ExerciseStatus.PUBLISHED);
        if (exercises.isEmpty()) {
            return List.of();
        }
        Map<Long, List<Attempt>> attempts = exerciseSubmissionRepository
                .findAttemptsInCourse(userId, courseId, SubmissionStatus.COMPLETED).stream()
                .filter(r -> lessonId.equals(r.getLessonId()))
                .map(r -> new Attempt(r.getExerciseId(), r.getGradingStatus(), r.getScore(), r.getMaxScore(),
                        r.getSubmittedAt()))
                .collect(Collectors.groupingBy(Attempt::exerciseId));
        return exercises.stream().map(e -> {
            ExerciseSummary s = RoadmapRules.summarize(attempts.getOrDefault(e.getId(), List.of()));
            return new ExerciseItem(e.getId(), e.getTitle(), e.getExerciseType(), s.state(), s.bestScore(),
                    e.getMaxScore(), s.attempts(), s.lastSubmittedAt());
        }).toList();
    }
}
