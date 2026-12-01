package vn.elearning.backend_elearing.exercises.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.elearning.backend_elearing.comon.dto.PageResponse;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;
import vn.elearning.backend_elearing.course.entity.Enrollment;
import vn.elearning.backend_elearing.course.enums.EnrollmentStatus;
import vn.elearning.backend_elearing.course.repository.EnrollmentRepository;
import vn.elearning.backend_elearing.exercises.dto.request.ExerciseSubmissionRequest;
import vn.elearning.backend_elearing.exercises.dto.request.PreviewExerciseRequest;
import vn.elearning.backend_elearing.exercises.dto.request.UserAnswer;
import vn.elearning.backend_elearing.exercises.dto.response.EssayFeedback;
import vn.elearning.backend_elearing.exercises.dto.response.ExerciseSubmissionResponse;
import vn.elearning.backend_elearing.exercises.dto.response.ExerciseSubmissionStatisticsResponse;
import vn.elearning.backend_elearing.exercises.dto.response.ExerciseSubmissionSummaryResponse;
import vn.elearning.backend_elearing.exercises.dto.response.QuestionOptionDetail;
import vn.elearning.backend_elearing.exercises.dto.response.QuestionResultResponse;
import vn.elearning.backend_elearing.exercises.dto.response.StartExerciseDetail;
import vn.elearning.backend_elearing.exercises.dto.response.StartExerciseOption;
import vn.elearning.backend_elearing.exercises.dto.response.StartExerciseQuestion;
import vn.elearning.backend_elearing.exercises.dto.response.StartExerciseSubmissionResponse;
import vn.elearning.backend_elearing.exercises.entity.Exercise;
import vn.elearning.backend_elearing.exercises.entity.ExerciseQuestion;
import vn.elearning.backend_elearing.exercises.entity.ExerciseSubmission;
import vn.elearning.backend_elearing.exercises.entity.Option;
import vn.elearning.backend_elearing.exercises.entity.Question;
import vn.elearning.backend_elearing.exercises.entity.SubmissionSnapshot;
import vn.elearning.backend_elearing.exercises.enums.ExerciseStatus;
import vn.elearning.backend_elearing.exercises.enums.ExerciseType;
import vn.elearning.backend_elearing.exercises.enums.GradingStatus;
import vn.elearning.backend_elearing.exercises.enums.QuestionType;
import vn.elearning.backend_elearing.exercises.enums.SubmissionStatus;
import vn.elearning.backend_elearing.ai.dto.response.EssayGrade;
import vn.elearning.backend_elearing.ai.service.EssayGradingService;
import vn.elearning.backend_elearing.exercises.repository.ExerciseRepository;
import vn.elearning.backend_elearing.exercises.repository.ExerciseSubmissionRepository;
import vn.elearning.backend_elearing.exercises.repository.SubmissionStatistics;
import vn.elearning.backend_elearing.exercises.service.ExerciseSubmissionService;
import vn.elearning.backend_elearing.user.entity.User;
import vn.elearning.backend_elearing.user.enums.UserRole;
import vn.elearning.backend_elearing.user.repository.UserRepository;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class ExerciseSubmissionServiceImpl implements ExerciseSubmissionService {

    // Cho trễ 30 giây bù độ trễ mạng
    private static final long GRACE_SECONDS = 30;
    // Thông báo cho FE khi AI chấm lỗi
    private static final String GRADING_FAILED_MESSAGE =
            "Hệ thống AI chưa chấm được bài tự luận. Bài làm đã được lưu, vui lòng thử chấm lại sau.";

    private final ExerciseSubmissionRepository submissionRepository;
    private final ExerciseRepository exerciseRepository;
    private final EnrollmentRepository enrollmentRepository;
    private final UserRepository userRepository;
    private final EssayGradingService essayGradingService;

    // Nộp bài: trắc nghiệm chấm ngay, tự luận chờ chấm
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

        // 3. Quá hạn: đóng lượt thành TIMEOUT
        if (now.isAfter(submission.getExpiresAt().plusSeconds(GRACE_SECONDS))) {
            submission.setStatus(SubmissionStatus.TIMEOUT);
            submissionRepository.save(submission);
            // noRollbackFor giữ lại trạng thái TIMEOUT
            throw new AppException(ErrorCode.SUBMISSION_EXPIRED);
        }

        // 4. Kiểm tra câu trả lời theo snapshot
        SubmissionSnapshot snapshot = submission.getSnapshot();
        Map<Long, UserAnswer> answers = validateAnswers(snapshot, request.answers());

        // 5. Lưu câu trả lời, chấm từng câu
        GradedQuestions graded = gradeQuestions(snapshot, answers, "submission " + submission.getId());

        // 6. Cập nhật lượt: snapshot mới, trạng thái
        submission.setStatus(SubmissionStatus.COMPLETED);
        submission.setSubmittedAt(now);
        applyGrading(submission, snapshot, graded, now);

        // 7. Lưu rồi trả kết quả
        return toSubmissionResponse(submissionRepository.save(submission));
    }

    // Giảng viên làm thử đề của mình: chấm như bài thật, không lưu
    @Override
    @Transactional(readOnly = true)
    public ExerciseSubmissionResponse previewExercise(Long exerciseId, PreviewExerciseRequest request, Long userId) {
        Instant now = Instant.now();

        // 1. Chỉ lấy đề thuộc khóa của giảng viên, trạng thái nào cũng được
        Exercise exercise = exerciseRepository.findByIdAndLesson_Chapter_Course_Teacher_Id(exerciseId, userId)
                .orElseThrow(() -> new AppException(ErrorCode.EXERCISE_NOT_FOUND));

        // 2. Chụp đề hiện tại, kiểm tra câu trả lời
        SubmissionSnapshot snapshot = toSnapshot(exercise);
        Map<Long, UserAnswer> answers = validateAnswers(snapshot, request.answers());

        // 3. Chấm từng câu giống bài thật
        GradedQuestions graded = gradeQuestions(snapshot, answers, "preview exercise " + exerciseId);

        // 4. Dựng lượt tạm để trả kết quả, không gọi save
        ExerciseSubmission preview = ExerciseSubmission.builder()
                .exercise(exercise)
                .maxScore(exercise.getMaxScore())
                .totalQuestions(snapshot.questions().size())
                .build();
        applyGrading(preview, snapshot, graded, now);
        return toSubmissionResponse(preview);
    }

    // Kết quả chấm các câu; gradingError khác null khi AI lỗi
    private record GradedQuestions(List<SubmissionSnapshot.SnapshotQuestion> questions, String gradingError) {
    }

    // Chấm từng câu: trắc nghiệm chấm ngay, tự luận chờ AI; AI lỗi thì dừng chấm câu tự luận sau
    private GradedQuestions gradeQuestions(SubmissionSnapshot snapshot, Map<Long, UserAnswer> answers, String logRef) {
        List<SubmissionSnapshot.SnapshotQuestion> gradedQuestions = new ArrayList<>();
        String gradingError = null;
        for (SubmissionSnapshot.SnapshotQuestion question : snapshot.questions()) {
            SubmissionSnapshot.SnapshotAnswer answer = toSnapshotAnswer(question, answers.get(question.questionId()));
            SubmissionSnapshot.SnapshotResult result = null;
            if (question.questionType() != QuestionType.ESSAY) {
                result = gradeChoice(question, answer);
            } else if (gradingError == null) {
                // Tự luận: chờ AI chấm xong
                try {
                    result = gradeEssay(question, answer);
                } catch (RuntimeException e) {
                    // AI lỗi: dừng chấm câu sau
                    log.warn("AI chấm tự luận lỗi, {}", logRef, e);
                    gradingError = e.getClass().getSimpleName() + ": " + e.getMessage();
                }
            }
            gradedQuestions.add(question.toBuilder().answer(answer).result(result).build());
        }
        return new GradedQuestions(gradedQuestions, gradingError);
    }

    // Ghi snapshot đã chấm, trạng thái chấm và điểm vào lượt
    private void applyGrading(ExerciseSubmission submission, SubmissionSnapshot snapshot,
                              GradedQuestions graded, Instant now) {
        List<SubmissionSnapshot.SnapshotQuestion> gradedQuestions = graded.questions();
        submission.setSnapshot(snapshot.toBuilder().questions(gradedQuestions).build());
        if (snapshot.exerciseType() == ExerciseType.MULTIPLE_CHOICE) {
            // Trắc nghiệm: có điểm ngay
            submission.setGradingStatus(GradingStatus.GRADED);
            submission.setScore(sumScore(gradedQuestions));
            submission.setCorrectCount(countCorrect(gradedQuestions));
            submission.setGradedAt(now);
        } else if (graded.gradingError() == null) {
            // Tự luận: AI chấm xong
            submission.setGradingStatus(GradingStatus.GRADED);
            submission.setScore(sumScore(gradedQuestions));
            submission.setGradedAt(now);
        } else {
            // AI lỗi: giữ bài, chờ chấm lại
            submission.setGradingStatus(GradingStatus.FAILED);
            submission.setGradingError(graded.gradingError());
        }
    }

    // Bắt đầu hoặc làm tiếp một lượt làm bài
    @Override
    @Transactional
    public StartExerciseSubmissionResponse startExercise(Long exerciseId, Long userId) {
        // Mốc thời gian dùng chung cho cả lượt
        Instant now = Instant.now();

        // 1. Chỉ học viên được làm bài
        User student = userRepository.findById(userId)
                .orElseThrow(() -> new AppException(ErrorCode.USER_NOT_FOUND));
        if (student.getRole() != UserRole.STUDENT) {
            throw new AppException(ErrorCode.FORBIDDEN);
        }

        // 2. Đề phải tồn tại và đã PUBLISHED
        Exercise exercise = exerciseRepository.findWithChapterById(exerciseId)
                .orElseThrow(() -> new AppException(ErrorCode.EXERCISE_NOT_FOUND));
        if (exercise.getStatus() != ExerciseStatus.PUBLISHED) {
            throw new AppException(ErrorCode.EXERCISE_NOT_AVAILABLE);
        }

        // 3. Học viên phải đăng ký khóa của đề
        Long courseId = exercise.getLesson().getChapter().getCourse().getId();
        // Chỉ chấp nhận enrollment ACTIVE hoặc COMPLETED
        boolean enrolled = enrollmentRepository.findByUserIdAndCourseId(userId, courseId)
                .map(Enrollment::getStatus)
                .filter(status -> status == EnrollmentStatus.ACTIVE || status == EnrollmentStatus.COMPLETED)
                .isPresent();
        if (!enrolled) {
            throw new AppException(ErrorCode.EXERCISE_NOT_ENROLLED);
        }

        // 4. Tìm lượt đang làm của học viên
        Optional<ExerciseSubmission> inProgress = submissionRepository
                .findByUser_IdAndExercise_IdAndStatus(userId, exerciseId, SubmissionStatus.IN_PROGRESS);
        if (inProgress.isPresent()) {
            ExerciseSubmission current = inProgress.get();
            // Còn hạn: trả lại lượt cũ
            if (now.isBefore(current.getExpiresAt())) {
                return toStartResponse(current, exercise.getId(), now, true);
            }
            // Hết hạn: đóng lượt cũ thành TIMEOUT
            current.setStatus(SubmissionStatus.TIMEOUT);
            submissionRepository.save(current);
            // Flush trước INSERT để tránh trùng unique index
            submissionRepository.flush();
        }

        // 5. Tạo lượt mới từ đề hiện tại
        // Cắt về micro giây cho khớp kiểu DB
        Instant startedAt = now.truncatedTo(ChronoUnit.MICROS);
        // Chụp đề, giáo viên sửa đề không ảnh hưởng
        SubmissionSnapshot snapshot = toSnapshot(exercise);
        ExerciseSubmission submission = ExerciseSubmission.builder()
                .user(student)
                .exercise(exercise)
                .status(SubmissionStatus.IN_PROGRESS)
                .startedAt(startedAt)
                // Hạn nộp: bắt đầu cộng thời gian làm
                .expiresAt(startedAt.plus(Duration.ofMinutes(exercise.getTimeLimit())))
                .maxScore(exercise.getMaxScore())
                .totalQuestions(snapshot.questions().size())
                .snapshot(snapshot)
                .build();

        // 6. Lưu lượt mới, trả đề cho học viên
        return toStartResponse(submissionRepository.save(submission), exercise.getId(), now, false);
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

        // 3. Dựng kết quả từ snapshot
        return toSubmissionResponse(submission);
    }

    // Lịch sử mọi lượt của học viên, mới nhất trước
    @Override
    @Transactional(readOnly = true)
    public PageResponse<ExerciseSubmissionSummaryResponse> getMySubmissions(
            Long userId, Long exerciseId, int page, int size) {
        // 1. Kiểm tra tham số phân trang
        if (page <= 0 || size <= 0) {
            throw new AppException(ErrorCode.INVALID_REQUEST);
        }
        Pageable pageable = PageRequest.of(page - 1, size, Sort.by("startedAt").descending());

        // 2. Lấy mọi trạng thái, lọc theo đề nếu có
        Page<ExerciseSubmission> submissions = exerciseId == null
                ? submissionRepository.findByUser_Id(userId, pageable)
                : submissionRepository.findByUser_IdAndExercise_Id(userId, exerciseId, pageable);

        // 3. Map từng lượt, thông tin đề lấy từ snapshot
        Page<ExerciseSubmissionSummaryResponse> summaries = submissions.map(this::toSummaryResponse);
        return new PageResponse<>(
                summaries.getContent(),
                summaries.getNumber() + 1,
                summaries.getSize(),
                summaries.getTotalElements(),
                summaries.getTotalPages()
        );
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

    // Một dòng lịch sử, không kèm đáp án
    private ExerciseSubmissionSummaryResponse toSummaryResponse(ExerciseSubmission submission) {
        SubmissionSnapshot snapshot = submission.getSnapshot();
        return ExerciseSubmissionSummaryResponse.builder()
                .submissionId(String.valueOf(submission.getId()))
                .submissionStatus(submission.getStatus())
                .gradingStatus(submission.getGradingStatus())
                // Lấy id từ proxy, không query bảng đề
                .exerciseId(String.valueOf(submission.getExercise().getId()))
                .exerciseTitle(snapshot.title())
                .difficulty(snapshot.difficulty())
                .exerciseType(snapshot.exerciseType())
                .timeLimit(snapshot.timeLimit())
                .score(submission.getScore())
                .maxScore(submission.getMaxScore())
                .correctCount(submission.getCorrectCount())
                .totalQuestions(submission.getTotalQuestions())
                .submittedAt(submission.getSubmittedAt())
                .build();
    }

    // Chụp đề, giữ đáp án và rubric để chấm
    private SubmissionSnapshot toSnapshot(Exercise exercise) {
        List<SubmissionSnapshot.SnapshotQuestion> questions = exercise.getExerciseQuestions().stream()
                .map(this::toSnapshotQuestion)
                .toList();
        return SubmissionSnapshot.builder()
                .title(exercise.getTitle())
                .description(exercise.getDescription())
                .exerciseType(exercise.getExerciseType())
                .difficulty(exercise.getDifficulty())
                .timeLimit(exercise.getTimeLimit())
                .maxScore(exercise.getMaxScore())
                .questions(questions)
                .build();
    }

    // Chụp câu trong đề (thứ tự, điểm theo đề; nội dung theo câu), tự luận không có lựa chọn
    private SubmissionSnapshot.SnapshotQuestion toSnapshotQuestion(ExerciseQuestion exerciseQuestion) {
        Question question = exerciseQuestion.getQuestion();
        List<SubmissionSnapshot.SnapshotOption> options = question.getQuestionType() == QuestionType.ESSAY
                ? null
                : question.getOptions().stream().map(this::toSnapshotOption).toList();
        return SubmissionSnapshot.SnapshotQuestion.builder()
                .questionId(question.getId())
                .orderIndex(exerciseQuestion.getOrderIndex())
                .content(question.getContent())
                .questionType(question.getQuestionType())
                .score(exerciseQuestion.getScore())
                .rubric(question.getRubric())
                .explanation(question.getExplanation())
                .options(options)
                .build();
    }

    // Chụp một lựa chọn kèm cờ đúng/sai
    private SubmissionSnapshot.SnapshotOption toSnapshotOption(Option option) {
        return SubmissionSnapshot.SnapshotOption.builder()
                .optionId(option.getId())
                .orderIndex(option.getOrderIndex())
                .content(option.getContent())
                .correct(Boolean.TRUE.equals(option.getIsCorrect()))
                .build();
    }

    // Dựng response từ snapshot, ẩn đáp án và rubric
    private StartExerciseSubmissionResponse toStartResponse(ExerciseSubmission submission, Long exerciseId, Instant now,
                                                            boolean resumed) {
        SubmissionSnapshot snapshot = submission.getSnapshot();
        StartExerciseDetail detail = StartExerciseDetail.builder()
                .id(String.valueOf(exerciseId))
                .title(snapshot.title())
                .description(snapshot.description())
                .exerciseType(snapshot.exerciseType())
                .difficulty(snapshot.difficulty())
                .timeLimit(snapshot.timeLimit())
                .maxScore(snapshot.maxScore())
                .questions(snapshot.questions().stream().map(this::toStartQuestion).toList())
                .build();

        // Số giây còn lại, không âm
        long remainingSeconds = Math.max(0, Duration.between(now, submission.getExpiresAt()).toSeconds());
        return StartExerciseSubmissionResponse.builder()
                .submissionId(String.valueOf(submission.getId()))
                .submissionStatus(submission.getStatus())
                .resumed(resumed)
                .exercise(detail)
                .startedAt(submission.getStartedAt())
                .expiresAt(submission.getExpiresAt())
                .remainingSeconds(remainingSeconds)
                .build();
    }

    // Map câu hỏi cho học viên, bỏ cờ đúng/sai
    private StartExerciseQuestion toStartQuestion(SubmissionSnapshot.SnapshotQuestion question) {
        List<StartExerciseOption> options = question.options() == null
                ? null
                : question.options().stream()
                .map(option -> StartExerciseOption.builder()
                        .id(String.valueOf(option.optionId()))
                        .content(option.content())
                        .orderIndex(option.orderIndex())
                        .build())
                .toList();
        return StartExerciseQuestion.builder()
                .id(String.valueOf(question.questionId()))
                .content(question.content())
                .questionType(question.questionType())
                .score(question.score())
                .orderIndex(question.orderIndex())
                .options(options)
                .build();
    }

    // Kiểm tra bài nộp, trả map theo mã câu
    private Map<Long, UserAnswer> validateAnswers(SubmissionSnapshot snapshot, List<UserAnswer> answers) {
        Map<Long, SubmissionSnapshot.SnapshotQuestion> questions = snapshot.questions().stream()
                .collect(Collectors.toMap(SubmissionSnapshot.SnapshotQuestion::questionId, q -> q));
        Map<Long, UserAnswer> result = new HashMap<>();
        for (UserAnswer answer : answers) {
            // Câu phải thuộc đề và không trùng
            if (answer == null) {
                throw new AppException(ErrorCode.SUBMISSION_INVALID_ANSWER);
            }
            Long questionId = Long.valueOf(answer.questionId());
            SubmissionSnapshot.SnapshotQuestion question = questions.get(questionId);
            if (question == null || result.put(questionId, answer) != null) {
                throw new AppException(ErrorCode.SUBMISSION_INVALID_ANSWER);
            }

            List<Long> selected = toLongIds(answer.selectedOptionIds());
            boolean hasText = answer.answerText() != null && !answer.answerText().isBlank();

            // Câu tự luận không nhận lựa chọn
            if (question.questionType() == QuestionType.ESSAY) {
                if (!selected.isEmpty()) {
                    throw new AppException(ErrorCode.SUBMISSION_INVALID_ANSWER);
                }
                continue;
            }

            // Câu trắc nghiệm không nhận văn bản
            if (hasText) {
                throw new AppException(ErrorCode.SUBMISSION_INVALID_ANSWER);
            }
            // Lựa chọn phải thuộc câu, không trùng
            Set<Long> optionIds = question.options().stream()
                    .map(SubmissionSnapshot.SnapshotOption::optionId)
                    .collect(Collectors.toSet());
            Set<Long> unique = new HashSet<>(selected);
            if (unique.size() != selected.size() || !optionIds.containsAll(unique)) {
                throw new AppException(ErrorCode.SUBMISSION_INVALID_ANSWER);
            }
            // Câu chọn một chỉ được chọn một
            if (question.questionType() == QuestionType.SINGLE_CHOICE && unique.size() > 1) {
                throw new AppException(ErrorCode.SUBMISSION_INVALID_ANSWER);
            }
        }
        return result;
    }

    // Đổi câu trả lời sang dạng lưu; bỏ trống trả null
    private SubmissionSnapshot.SnapshotAnswer toSnapshotAnswer(SubmissionSnapshot.SnapshotQuestion question,
                                                               UserAnswer answer) {
        if (answer == null) {
            return null;
        }
        if (question.questionType() == QuestionType.ESSAY) {
            String text = answer.answerText() == null ? "" : answer.answerText().strip();
            return text.isEmpty() ? null : SubmissionSnapshot.SnapshotAnswer.builder().text(text).build();
        }
        List<Long> selected = toLongIds(answer.selectedOptionIds());
        return selected.isEmpty()
                ? null
                : SubmissionSnapshot.SnapshotAnswer.builder().optionIds(List.copyOf(selected)).build();
    }

    // Đổi id lựa chọn dạng chuỗi sang Long (đã kiểm tra định dạng ở request)
    private List<Long> toLongIds(List<String> ids) {
        return ids == null ? List.of() : ids.stream().map(Long::valueOf).toList();
    }

    // Trắc nghiệm: khớp đúng tập đáp án mới có điểm
    private SubmissionSnapshot.SnapshotResult gradeChoice(SubmissionSnapshot.SnapshotQuestion question,
                                                          SubmissionSnapshot.SnapshotAnswer answer) {
        Set<Long> selected = answer == null ? Set.of() : new HashSet<>(answer.optionIds());
        boolean correct = !selected.isEmpty() && selected.equals(correctOptionIds(question));
        return SubmissionSnapshot.SnapshotResult.builder()
                .correct(correct)
                .earnedScore(correct ? question.score() : BigDecimal.ZERO)
                .build();
    }

    // Tự luận: bỏ trống 0 điểm, có bài thì AI chấm
    private SubmissionSnapshot.SnapshotResult gradeEssay(SubmissionSnapshot.SnapshotQuestion question,
                                                         SubmissionSnapshot.SnapshotAnswer answer) {
        if (answer == null) {
            return SubmissionSnapshot.SnapshotResult.builder().earnedScore(BigDecimal.ZERO).build();
        }
        EssayGrade grade = essayGradingService.grade(
                question.content(), question.rubric(), question.score(), answer.text());
        if (grade == null || grade.score() == null) {
            throw new IllegalStateException("AI không trả điểm");
        }
        // Kẹp điểm vào [0, điểm câu]
        BigDecimal score = grade.score().max(BigDecimal.ZERO).min(question.score())
                .setScale(2, RoundingMode.HALF_UP);
        return SubmissionSnapshot.SnapshotResult.builder()
                .earnedScore(score)
                .strengths(grade.strengths())
                .weaknesses(grade.weaknesses())
                .improvements(grade.improvements())
                .build();
    }

    // Tập id đáp án đúng của câu
    private Set<Long> correctOptionIds(SubmissionSnapshot.SnapshotQuestion question) {
        return question.options().stream()
                .filter(SubmissionSnapshot.SnapshotOption::correct)
                .map(SubmissionSnapshot.SnapshotOption::optionId)
                .collect(Collectors.toSet());
    }

    // Tổng điểm các câu đã chấm
    private BigDecimal sumScore(List<SubmissionSnapshot.SnapshotQuestion> questions) {
        return questions.stream()
                .map(q -> q.result() == null ? BigDecimal.ZERO : q.result().earnedScore())
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    // Đếm câu trắc nghiệm làm đúng
    private int countCorrect(List<SubmissionSnapshot.SnapshotQuestion> questions) {
        return (int) questions.stream()
                .filter(q -> q.result() != null && Boolean.TRUE.equals(q.result().correct()))
                .count();
    }

    // Dựng kết quả từ snapshot đã chấm
    private ExerciseSubmissionResponse toSubmissionResponse(ExerciseSubmission submission) {
        SubmissionSnapshot snapshot = submission.getSnapshot();
        return ExerciseSubmissionResponse.builder()
                // Làm thử không có id lượt, để null thay vì chuỗi "null"
                .submissionId(submission.getId() == null ? null : String.valueOf(submission.getId()))
                .submissionStatus(submission.getStatus())
                .gradingStatus(submission.getGradingStatus())
                .exerciseId(String.valueOf(submission.getExercise().getId()))
                .exerciseTitle(snapshot.title())
                .exerciseType(snapshot.exerciseType())
                .totalScore(submission.getScore())
                .maxScore(submission.getMaxScore())
                .correctCount(submission.getCorrectCount())
                .totalQuestions(submission.getTotalQuestions())
                .startedAt(submission.getStartedAt())
                .submittedAt(submission.getSubmittedAt())
                // Không lộ lỗi nội bộ cho FE
                .failureMessage(submission.getGradingStatus() == GradingStatus.FAILED
                        ? GRADING_FAILED_MESSAGE
                        : null)
                .results(snapshot.questions().stream().map(this::toQuestionResult).toList())
                .build();
    }

    // Kết quả một câu, lúc này được lộ đáp án
    private QuestionResultResponse toQuestionResult(SubmissionSnapshot.SnapshotQuestion question) {
        SubmissionSnapshot.SnapshotAnswer answer = question.answer();
        SubmissionSnapshot.SnapshotResult result = question.result();
        boolean essay = question.questionType() == QuestionType.ESSAY;

        QuestionResultResponse.QuestionResultResponseBuilder builder = QuestionResultResponse.builder()
                .questionId(String.valueOf(question.questionId()))
                .orderIndex(question.orderIndex())
                .content(question.content())
                .questionType(question.questionType())
                .maxScore(question.score())
                .score(result == null ? null : result.earnedScore());

        if (essay) {
            // Tự luận: bài làm, nhận xét nếu AI đã chấm
            boolean hasFeedback = result != null && result.strengths() != null;
            return builder
                    .answerText(answer == null ? null : answer.text())
                    .feedback(hasFeedback
                            ? EssayFeedback.builder()
                                    .strengths(result.strengths())
                                    .weaknesses(result.weaknesses())
                                    .improvements(result.improvements())
                                    .build()
                            : null)
                    .build();
        }

        // Trắc nghiệm: lựa chọn, đáp án, giải thích
        return builder
                .isCorrect(result == null ? null : result.correct())
                .options(question.options().stream()
                        .map(option -> QuestionOptionDetail.builder()
                                .id(String.valueOf(option.optionId()))
                                .orderIndex(option.orderIndex())
                                .content(option.content())
                                .isCorrect(option.correct())
                                .build())
                        .toList())
                .userSelectedOptionIds(answer == null
                        ? List.of()
                        : answer.optionIds().stream().map(String::valueOf).toList())
                .correctOptionIds(question.options().stream()
                        .filter(SubmissionSnapshot.SnapshotOption::correct)
                        .map(option -> String.valueOf(option.optionId()))
                        .toList())
                .explanation(question.explanation())
                .build();
    }
}
