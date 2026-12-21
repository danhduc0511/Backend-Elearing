package vn.elearning.backend_elearing.course.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.elearning.backend_elearing.comon.dto.PageResponse;
import vn.elearning.backend_elearing.config.CacheNames;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;
import vn.elearning.backend_elearing.course.dto.request.RatingReplyRequest;
import vn.elearning.backend_elearing.course.dto.request.RatingRequest;
import vn.elearning.backend_elearing.course.dto.response.MyRatingResponse;
import vn.elearning.backend_elearing.course.dto.response.RatingResponse;
import vn.elearning.backend_elearing.course.dto.response.RatingSummaryResponse;
import vn.elearning.backend_elearing.course.entity.Course;
import vn.elearning.backend_elearing.course.entity.CourseRating;
import vn.elearning.backend_elearing.course.enums.CourseStaus;
import vn.elearning.backend_elearing.course.enums.EnrollmentStatus;
import vn.elearning.backend_elearing.course.enums.RatingBlockReason;
import vn.elearning.backend_elearing.course.repository.CourseRatingRepository;
import vn.elearning.backend_elearing.course.repository.CourseRepository;
import vn.elearning.backend_elearing.course.repository.EnrollmentRepository;
import vn.elearning.backend_elearing.course.service.CourseRatingService;
import vn.elearning.backend_elearing.notification.dto.NotificationParams;
import vn.elearning.backend_elearing.notification.enums.NotificationType;
import vn.elearning.backend_elearing.notification.event.NotificationPublisher;
import vn.elearning.backend_elearing.user.entity.User;
import vn.elearning.backend_elearing.user.repository.UserRepository;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

@Service
@RequiredArgsConstructor
public class CourseRatingServiceImpl implements CourseRatingService {

    static final int MAX_PAGE_SIZE = 50;

    private final CourseRepository courseRepository;
    private final EnrollmentRepository enrollmentRepository;
    private final CourseRatingRepository ratingRepository;
    private final UserRepository userRepository;
    private final NotificationPublisher notificationPublisher;
    private final Clock clock;

    @Override
    @Transactional(readOnly = true)
    public PageResponse<RatingResponse> getRatings(Long courseId, Integer stars, boolean unreplied, int page, int size) {
        if (page < 1 || size < 1 || size > MAX_PAGE_SIZE || (stars != null && (stars < 1 || stars > 5))) {
            throw new AppException(ErrorCode.INVALID_REQUEST);
        }
        findPublishedCourse(courseId);
        PageRequest pageable = PageRequest.of(page - 1, size,
                Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id")));
        return PageResponse.from(ratingRepository.findVisible(courseId, stars, unreplied, pageable)
                .map(RatingResponse::from));
    }

    @Override
    @Transactional(readOnly = true)
    public RatingSummaryResponse getSummary(Long courseId) {
        findPublishedCourse(courseId);
        Map<Integer, Long> byStars = ratingRepository.countByStars(courseId).stream()
                .collect(Collectors.toMap(CourseRatingRepository.StarCount::getStars,
                        CourseRatingRepository.StarCount::getCount));
        long count = byStars.values().stream().mapToLong(Long::longValue).sum();
        long total = byStars.entrySet().stream().mapToLong(e -> e.getKey() * e.getValue()).sum();
        List<RatingSummaryResponse.StarCount> distribution = IntStream.rangeClosed(1, 5)
                .map(i -> 6 - i)
                .mapToObj(s -> new RatingSummaryResponse.StarCount(s, byStars.getOrDefault(s, 0L)))
                .toList();
        return new RatingSummaryResponse(
                count == 0 ? null : round((double) total / count),
                count,
                distribution,
                ratingRepository.countByCourse_IdAndHiddenFalseAndReplyIsNull(courseId));
    }

    @Override
    @Transactional(readOnly = true)
    public MyRatingResponse getMine(Long courseId, Long userId) {
        Course course = findPublishedCourse(courseId);
        Optional<CourseRating> mine = ratingRepository.findByCourseAndUser(courseId, userId);
        if (mine.isPresent()) {
            return new MyRatingResponse(RatingResponse.from(mine.get()), false, null);
        }
        RatingBlockReason reason = blockReason(course, userId);
        return new MyRatingResponse(null, reason == null, reason);
    }

    @Override
    @Transactional
    // Điểm đánh giá nằm trong danh sách / chi tiết khóa đang cache
    @CacheEvict(cacheNames = {CacheNames.COURSE_LIST, CacheNames.COURSE_DETAIL}, allEntries = true)
    public RatingResponse create(Long courseId, Long userId, RatingRequest request) {
        Course course = findPublishedCourse(courseId);
        RatingBlockReason reason = blockReason(course, userId);
        if (reason == RatingBlockReason.OWN_COURSE) {
            throw new AppException(ErrorCode.RATING_OWN_COURSE);
        }
        if (reason == RatingBlockReason.NOT_ENROLLED) {
            throw new AppException(ErrorCode.RATING_NOT_ENROLLED);
        }
        if (ratingRepository.existsByCourse_IdAndUser_Id(courseId, userId)) {
            throw new AppException(ErrorCode.RATING_ALREADY_EXISTS);
        }
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new AppException(ErrorCode.UNAUTHENTICATED));

        CourseRating rating;
        try {
            rating = ratingRepository.saveAndFlush(CourseRating.builder()
                    .course(course)
                    .user(user)
                    .stars(request.stars())
                    .comment(clean(request.comment()))
                    .build());
        } catch (DataIntegrityViolationException e) {
            // Hai request cùng lúc: UNIQUE (course_id, user_id) chặn bản thứ hai
            throw new AppException(ErrorCode.RATING_ALREADY_EXISTS);
        }

        // Báo giảng viên trên chuông; chỉ đẩy đi sau khi transaction commit
        if (course.getTeacher() != null) {
            Map<String, String> params = new HashMap<>();
            params.put(NotificationParams.COURSE_ID, String.valueOf(course.getId()));
            params.put(NotificationParams.COURSE_TITLE, course.getTitle());
            params.put(NotificationParams.STUDENT_NAME, user.getFullName());
            params.put(NotificationParams.STARS, String.valueOf(rating.getStars()));
            notificationPublisher.publish(NotificationType.COURSE_RATED, course.getTeacher().getId(), params);
        }
        return RatingResponse.from(rating);
    }

    @Override
    @Transactional
    // Điểm đánh giá nằm trong danh sách / chi tiết khóa đang cache
    @CacheEvict(cacheNames = {CacheNames.COURSE_LIST, CacheNames.COURSE_DETAIL}, allEntries = true)
    public RatingResponse updateMine(Long courseId, Long userId, RatingRequest request) {
        findPublishedCourse(courseId);
        CourseRating rating = ratingRepository.findByCourseAndUser(courseId, userId)
                .orElseThrow(() -> new AppException(ErrorCode.RATING_NOT_FOUND));
        rating.setStars(request.stars());
        rating.setComment(clean(request.comment()));
        return RatingResponse.from(ratingRepository.saveAndFlush(rating));
    }

    @Override
    @Transactional
    // Điểm đánh giá nằm trong danh sách / chi tiết khóa đang cache
    @CacheEvict(cacheNames = {CacheNames.COURSE_LIST, CacheNames.COURSE_DETAIL}, allEntries = true)
    public void deleteMine(Long courseId, Long userId) {
        findPublishedCourse(courseId);
        CourseRating rating = ratingRepository.findByCourseAndUser(courseId, userId)
                .orElseThrow(() -> new AppException(ErrorCode.RATING_NOT_FOUND));
        ratingRepository.delete(rating);
    }

    @Override
    @Transactional
    public RatingResponse reply(Long courseId, Long ratingId, Long teacherId, RatingReplyRequest request) {
        CourseRating rating = findRatingForTeacher(courseId, ratingId, teacherId);
        rating.setReply(request.content().strip());
        rating.setRepliedAt(Instant.now(clock));
        return RatingResponse.from(ratingRepository.saveAndFlush(rating));
    }

    @Override
    @Transactional
    public void deleteReply(Long courseId, Long ratingId, Long teacherId) {
        CourseRating rating = findRatingForTeacher(courseId, ratingId, teacherId);
        rating.setReply(null);
        rating.setRepliedAt(null);
        ratingRepository.save(rating);
    }

    @Override
    @Transactional(readOnly = true)
    public Map<Long, Stats> getStats(Collection<Long> courseIds) {
        if (courseIds == null || courseIds.isEmpty()) {
            return Map.of();
        }
        Map<Long, Stats> result = new HashMap<>();
        ratingRepository.findStats(courseIds).forEach(s ->
                result.put(s.getCourseId(), new Stats(s.getAverage() == null ? null : round(s.getAverage()), s.getCount())));
        return result;
    }

    // Khóa phải tồn tại và đã xuất bản
    private Course findPublishedCourse(Long courseId) {
        Course course = courseRepository.findById(courseId)
                .orElseThrow(() -> new AppException(ErrorCode.COURSE_NOT_FOUND));
        if (course.getCourseStaus() != CourseStaus.PUBLISHED) {
            throw new AppException(ErrorCode.COURSE_NOT_FOUND);
        }
        return course;
    }

    // null = được viết đánh giá; chỉ cần đã mua (ghi danh ACTIVE/COMPLETED), không cần học bài nào
    private RatingBlockReason blockReason(Course course, Long userId) {
        if (course.getTeacher() != null && course.getTeacher().getId().equals(userId)) {
            return RatingBlockReason.OWN_COURSE;
        }
        boolean bought = enrollmentRepository.findByUserIdAndCourseId(userId, course.getId())
                .map(e -> e.getStatus() == EnrollmentStatus.ACTIVE || e.getStatus() == EnrollmentStatus.COMPLETED)
                .orElse(false);
        return bought ? null : RatingBlockReason.NOT_ENROLLED;
    }

    // Đánh giá phải thuộc khóa trên đường dẫn, và người gọi là giảng viên của khóa
    private CourseRating findRatingForTeacher(Long courseId, Long ratingId, Long teacherId) {
        CourseRating rating = ratingRepository.findWithUserAndCourse(ratingId)
                .filter(r -> r.getCourse().getId().equals(courseId))
                .orElseThrow(() -> new AppException(ErrorCode.RATING_NOT_FOUND));
        Course course = rating.getCourse();
        if (course.getTeacher() == null || !course.getTeacher().getId().equals(teacherId)) {
            throw new AppException(ErrorCode.RATING_REPLY_FORBIDDEN);
        }
        return rating;
    }

    private static String clean(String comment) {
        if (comment == null) {
            return null;
        }
        String s = comment.strip();
        return s.isEmpty() ? null : s;
    }

    private static double round(double value) {
        return BigDecimal.valueOf(value).setScale(1, RoundingMode.HALF_UP).doubleValue();
    }
}
