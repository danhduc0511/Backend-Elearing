package vn.elearning.backend_elearing.exercises.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.elearning.backend_elearing.comon.dto.PageResponse;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;
import vn.elearning.backend_elearing.comon.util.TextUtils;
import vn.elearning.backend_elearing.course.entity.Enrollment;
import vn.elearning.backend_elearing.course.enums.EnrollmentStatus;
import vn.elearning.backend_elearing.course.repository.EnrollmentRepository;
import vn.elearning.backend_elearing.exercises.dto.request.ExerciseSubmissionRequest;
import vn.elearning.backend_elearing.exercises.dto.request.PreviewExerciseRequest;
import vn.elearning.backend_elearing.exercises.dto.request.UserAnswer;
import vn.elearning.backend_elearing.exercises.dto.response.ExerciseSubmissionResponse;
import vn.elearning.backend_elearing.exercises.dto.response.ExerciseSubmissionStatisticsResponse;
import vn.elearning.backend_elearing.exercises.dto.response.ExerciseSubmissionSummaryResponse;
import vn.elearning.backend_elearing.exercises.dto.response.SubmissionCourseResponse;
import vn.elearning.backend_elearing.exercises.dto.response.StartExerciseSubmissionResponse;
import vn.elearning.backend_elearing.exercises.dto.response.TeacherSubmissionSummaryResponse;
import vn.elearning.backend_elearing.exercises.entity.Exercise;
import vn.elearning.backend_elearing.exercises.entity.ExerciseSubmission;
import vn.elearning.backend_elearing.exercises.entity.SubmissionSnapshot;
import vn.elearning.backend_elearing.exercises.enums.ExerciseStatus;
import vn.elearning.backend_elearing.exercises.enums.GradingStatus;
import vn.elearning.backend_elearing.exercises.enums.SubmissionStatus;
import vn.elearning.backend_elearing.exercises.mapper.SubmissionMapper;
import vn.elearning.backend_elearing.exercises.repository.ExerciseRepository;
import vn.elearning.backend_elearing.exercises.repository.ExerciseSubmissionRepository;
import vn.elearning.backend_elearing.exercises.repository.SubmissionStatistics;
import vn.elearning.backend_elearing.exercises.service.ExerciseAccess;
import vn.elearning.backend_elearing.exercises.service.ExerciseSubmissionService;
import vn.elearning.backend_elearing.exercises.service.PagingRules;
import vn.elearning.backend_elearing.exercises.service.SubmissionAnswerValidator;
import vn.elearning.backend_elearing.exercises.service.SubmissionGrader;
import vn.elearning.backend_elearing.user.entity.User;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class ExerciseSubmissionServiceImpl implements ExerciseSubmissionService {

    // Cho trễ 30 giây bù độ trễ mạng
    private static final long GRACE_SECONDS = 30;
    private static final int TEACHER_MAX_PAGE_SIZE = 50;

    private final ExerciseSubmissionRepository submissionRepository;
    private final ExerciseRepository exerciseRepository;
    private final EnrollmentRepository enrollmentRepository;
    private final ExerciseAccess exerciseAccess;
    private final SubmissionAnswerValidator answerValidator;
    private final SubmissionGrader grader;
    private final SubmissionMapper submissionMapper;

    // Nộp bài: trắc nghiệm, lập trình chấm ngay; tự luận chờ AI chấm
    @Override
    @Transactional(noRollbackFor = AppException.class)
    public ExerciseSubmissionResponse submitExercise(ExerciseSubmissionRequest request, Long userId) {
        Instant now = Instant.now();

        // 1. Lượt phải thuộc học viên đang gọi
        ExerciseSubmission submission = submissionRepository.findByIdAndUser_Id(Long.valueOf(request.submissionId()), userId)
                .orElseThrow(() -> new AppException(ErrorCode.SUBMISSION_NOT_FOUND));

        // 2. Chỉ nộp lượt đang làm, chặn nộp hai lần
        if (submission.getStatus() != SubmissionStatus.IN_PROGRESS) {
            throw new AppException(ErrorCode.SUBMISSION_NOT_IN_PROGRESS);
        }

        // 3. Quá hạn: đóng lượt thành TIMEOUT (noRollbackFor giữ lại trạng thái này)
        if (now.isAfter(submission.getExpiresAt().plusSeconds(GRACE_SECONDS))) {
            submission.setStatus(SubmissionStatus.TIMEOUT);
            submissionRepository.save(submission);
            throw new AppException(ErrorCode.SUBMISSION_EXPIRED);
        }

        // 4. Kiểm tra câu trả lời theo bản chụp rồi chấm
        SubmissionSnapshot snapshot = submission.getSnapshot();
        Map<Long, UserAnswer> answers = answerValidator.validate(snapshot, request.answers());
        // Chấm trước khi đóng lượt: máy chấm code lỗi (5017) thì lượt vẫn IN_PROGRESS để nộp lại
        grader.grade(submission, snapshot, answers, "submission " + submission.getId(), now);
        submission.setStatus(SubmissionStatus.COMPLETED);
        submission.setSubmittedAt(now);

        // 5. Lưu rồi trả kết quả
        return submissionMapper.toSubmissionResponse(submissionRepository.save(submission));
    }

    // Giảng viên làm thử đề của mình: chấm như bài thật, không lưu
    @Override
    @Transactional(readOnly = true)
    public ExerciseSubmissionResponse previewExercise(Long exerciseId, PreviewExerciseRequest request, Long userId) {
        // 1. Chỉ lấy đề thuộc khóa của giảng viên, trạng thái nào cũng được
        Exercise exercise = exerciseRepository.findByIdAndLesson_Chapter_Course_Teacher_Id(exerciseId, userId)
                .orElseThrow(() -> new AppException(ErrorCode.EXERCISE_NOT_FOUND));

        // 2. Chụp đề hiện tại, kiểm tra câu trả lời
        SubmissionSnapshot snapshot = submissionMapper.toSnapshot(exercise);
        Map<Long, UserAnswer> answers = answerValidator.validate(snapshot, request.answers());

        // 3. Chấm vào một lượt tạm, không gọi save
        ExerciseSubmission preview = ExerciseSubmission.builder()
                .exercise(exercise)
                .maxScore(exercise.getMaxScore())
                .totalQuestions(snapshot.questions().size())
                .build();
        grader.grade(preview, snapshot, answers, "preview exercise " + exerciseId, Instant.now());
        return submissionMapper.toSubmissionResponse(preview);
    }

    // Bắt đầu hoặc làm tiếp một lượt làm bài
    @Override
    @Transactional
    public StartExerciseSubmissionResponse startExercise(Long exerciseId, Long userId) {
        // Mốc thời gian dùng chung cho cả lượt
        Instant now = Instant.now();

        // 1. Chỉ học viên được làm bài
        User student = exerciseAccess.requireStudent(userId);

        // 2. Đề phải tồn tại và đã PUBLISHED
        Exercise exercise = exerciseRepository.findWithChapterById(exerciseId)
                .orElseThrow(() -> new AppException(ErrorCode.EXERCISE_NOT_FOUND));
        if (exercise.getStatus() != ExerciseStatus.PUBLISHED) {
            throw new AppException(ErrorCode.EXERCISE_NOT_AVAILABLE);
        }

        // 3. Học viên phải đăng ký khóa của đề (ACTIVE hoặc COMPLETED)
        Long courseId = exercise.getLesson().getChapter().getCourse().getId();
        boolean enrolled = enrollmentRepository.findByUserIdAndCourseId(userId, courseId)
                .map(Enrollment::getStatus)
                .filter(status -> status == EnrollmentStatus.ACTIVE || status == EnrollmentStatus.COMPLETED)
                .isPresent();
        if (!enrolled) {
            throw new AppException(ErrorCode.EXERCISE_NOT_ENROLLED);
        }

        // 4. Lượt đang làm còn hạn thì trả lại; hết hạn thì đóng thành TIMEOUT
        Optional<ExerciseSubmission> inProgress = submissionRepository
                .findByUser_IdAndExercise_IdAndStatus(userId, exerciseId, SubmissionStatus.IN_PROGRESS);
        if (inProgress.isPresent()) {
            ExerciseSubmission current = inProgress.get();
            if (now.isBefore(current.getExpiresAt())) {
                return submissionMapper.toStartResponse(current, exercise.getId(), now, true);
            }
            current.setStatus(SubmissionStatus.TIMEOUT);
            submissionRepository.save(current);
            // Flush trước INSERT để tránh trùng unique index
            submissionRepository.flush();
        }

        // 5. Tạo lượt mới từ bản chụp đề hiện tại (giảng viên sửa đề sau đó không ảnh hưởng)
        Instant startedAt = now.truncatedTo(ChronoUnit.MICROS); // khớp độ chính xác của DB
        SubmissionSnapshot snapshot = submissionMapper.toSnapshot(exercise);
        ExerciseSubmission submission = ExerciseSubmission.builder()
                .user(student)
                .exercise(exercise)
                .status(SubmissionStatus.IN_PROGRESS)
                .startedAt(startedAt)
                .expiresAt(startedAt.plus(Duration.ofMinutes(exercise.getTimeLimit())))
                .maxScore(exercise.getMaxScore())
                .totalQuestions(snapshot.questions().size())
                .snapshot(snapshot)
                .build();

        // 6. Lưu lượt mới, trả đề cho học viên
        return submissionMapper.toStartResponse(submissionRepository.save(submission), exercise.getId(), now, false);
    }

    // Xem lại một lượt đã kết thúc
    @Override
    @Transactional(readOnly = true)
    public ExerciseSubmissionResponse getSubmission(Long submissionId, Long userId) {
        // 1. Lượt phải thuộc học viên đang gọi
        ExerciseSubmission submission = submissionRepository.findByIdAndUser_Id(submissionId, userId)
                .orElseThrow(() -> new AppException(ErrorCode.SUBMISSION_NOT_FOUND));

        // 2. Chưa nộp thì không xem, tránh lộ đáp án
        if (submission.getStatus() == SubmissionStatus.IN_PROGRESS) {
            throw new AppException(ErrorCode.SUBMISSION_NOT_SUBMITTED);
        }
        return submissionMapper.toSubmissionResponse(submission);
    }

    // Lịch sử mọi lượt của học viên, mới nhất trước; lọc theo đề (ưu tiên) hoặc theo khóa
    @Override
    @Transactional(readOnly = true)
    public PageResponse<ExerciseSubmissionSummaryResponse> getMySubmissions(
            Long userId, Long exerciseId, Long courseId, int page, int size) {
        Pageable pageable = PagingRules.pageable(page, size, Sort.by("startedAt").descending());
        Page<ExerciseSubmission> submissions;
        if (exerciseId != null) {
            submissions = submissionRepository.findByUser_IdAndExercise_Id(userId, exerciseId, pageable);
        } else if (courseId != null) {
            submissions = submissionRepository.findByUser_IdAndExercise_Lesson_Chapter_Course_Id(
                    userId, courseId, pageable);
        } else {
            submissions = submissionRepository.findByUser_Id(userId, pageable);
        }
        return PageResponse.from(submissions.map(submissionMapper::toSummaryResponse));
    }

    // Các khóa đã có lượt làm bài, kèm số lượt, làm bộ lọc cho lịch sử
    @Override
    @Transactional(readOnly = true)
    public List<SubmissionCourseResponse> getMySubmissionCourses(Long userId) {
        return submissionRepository.countByCourse(userId).stream()
                .map(row -> SubmissionCourseResponse.builder()
                        .courseId(String.valueOf(row.getCourseId()))
                        .courseTitle(row.getCourseTitle())
                        .submissionCount(row.getSubmissionCount())
                        .build())
                .toList();
    }

    // Thống kê các lượt đã chấm của học viên
    @Override
    @Transactional(readOnly = true)
    public ExerciseSubmissionStatisticsResponse getMyStatistics(Long userId) {
        // 1. Tổng hợp bằng một query
        SubmissionStatistics stats = submissionRepository
                .getStatistics(userId, SubmissionStatus.COMPLETED, GradingStatus.GRADED);
        long totalQuestions = stats.getTotalQuestions().longValue();
        long totalCorrect = stats.getTotalCorrect().longValue();

        // 2. Điểm trung bình thang 10, chưa có lượt thì 0
        BigDecimal avgScore = stats.getAvgScore() == null
                ? BigDecimal.ZERO
                : new BigDecimal(stats.getAvgScore().toString()).setScale(2, RoundingMode.HALF_UP);

        // 3. Độ chính xác câu trắc nghiệm, theo phần trăm
        BigDecimal accuracy = totalQuestions == 0
                ? BigDecimal.ZERO
                : BigDecimal.valueOf(totalCorrect * 100)
                        .divide(BigDecimal.valueOf(totalQuestions), 2, RoundingMode.HALF_UP);

        return ExerciseSubmissionStatisticsResponse.builder()
                .totalSubmissions(stats.getTotalSubmissions().longValue())
                .totalQuestions(totalQuestions)
                .totalCorrect(totalCorrect)
                .totalWrong(totalQuestions - totalCorrect)
                .avgScore(avgScore)
                .accuracy(accuracy)
                .perfectScores(stats.getPerfectScores().longValue())
                .build();
    }

    // Lượt của học viên trong các khóa của giảng viên, mới bắt đầu trước; không lọc trạng thái thì bỏ lượt đang làm
    @Override
    @Transactional(readOnly = true)
    public PageResponse<TeacherSubmissionSummaryResponse> getTeacherSubmissions(
            Long userId, Long courseId, Long exerciseId, SubmissionStatus status, String keyword, int page, int size) {
        // 1. Kiểm tra phân trang và vai trò
        Pageable pageable = PagingRules.pageable(page, size, TEACHER_MAX_PAGE_SIZE, "startedAt", "desc",
                Set.of("startedAt"));
        exerciseAccess.requireTeacher(userId);

        // 2. Có lọc khóa thì khóa phải thuộc giảng viên
        if (courseId != null) {
            exerciseAccess.findOwnedCourse(courseId, userId);
        }

        // 3. Truy vấn một lần, đã fetch học viên, đề, bài học, chương, khóa
        Page<ExerciseSubmission> submissions = submissionRepository.searchForTeacher(
                userId, courseId, exerciseId, status, TextUtils.likePattern(keyword), pageable);
        return PageResponse.from(submissions.map(submissionMapper::toTeacherSummaryResponse));
    }

    // Chi tiết một lượt của học viên, chỉ khi đề thuộc khóa của giảng viên
    @Override
    @Transactional(readOnly = true)
    public ExerciseSubmissionResponse getTeacherSubmission(Long submissionId, Long userId) {
        exerciseAccess.requireTeacher(userId);
        ExerciseSubmission submission = submissionRepository
                .findByIdAndExercise_Lesson_Chapter_Course_Teacher_Id(submissionId, userId)
                .orElseThrow(() -> new AppException(ErrorCode.SUBMISSION_NOT_FOUND));

        // Học viên đang làm thì chưa xem được
        if (submission.getStatus() == SubmissionStatus.IN_PROGRESS) {
            throw new AppException(ErrorCode.SUBMISSION_NOT_SUBMITTED);
        }
        return submissionMapper.toSubmissionResponse(submission);
    }
}
