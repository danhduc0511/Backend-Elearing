package vn.elearning.backend_elearing.course.service;

import vn.elearning.backend_elearing.comon.dto.PageResponse;
import vn.elearning.backend_elearing.course.dto.request.RatingReplyRequest;
import vn.elearning.backend_elearing.course.dto.request.RatingRequest;
import vn.elearning.backend_elearing.course.dto.response.MyRatingResponse;
import vn.elearning.backend_elearing.course.dto.response.RatingResponse;
import vn.elearning.backend_elearing.course.dto.response.RatingSummaryResponse;

import java.util.Collection;
import java.util.Map;

public interface CourseRatingService {

    PageResponse<RatingResponse> getRatings(Long courseId, Integer stars, boolean unreplied, int page, int size);

    RatingSummaryResponse getSummary(Long courseId);

    MyRatingResponse getMine(Long courseId, Long userId);

    RatingResponse create(Long courseId, Long userId, RatingRequest request);

    RatingResponse updateMine(Long courseId, Long userId, RatingRequest request);

    void deleteMine(Long courseId, Long userId);

    RatingResponse reply(Long courseId, Long ratingId, Long teacherId, RatingReplyRequest request);

    void deleteReply(Long courseId, Long ratingId, Long teacherId);

    /** Điểm trung bình (làm tròn 1 chữ số) và số lượt của nhiều khóa; khóa chưa có đánh giá không có trong map. */
    Map<Long, Stats> getStats(Collection<Long> courseIds);

    record Stats(Double average, long count) {
    }
}
