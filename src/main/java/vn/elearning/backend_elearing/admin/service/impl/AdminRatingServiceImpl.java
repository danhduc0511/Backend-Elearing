package vn.elearning.backend_elearing.admin.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.elearning.backend_elearing.admin.dto.response.AdminRatingResponse;
import vn.elearning.backend_elearing.admin.service.AdminRatingService;
import vn.elearning.backend_elearing.audit.enums.AuditAction;
import vn.elearning.backend_elearing.audit.enums.AuditTargetType;
import vn.elearning.backend_elearing.audit.service.AuditLogService;
import vn.elearning.backend_elearing.comon.dto.PageResponse;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;
import vn.elearning.backend_elearing.config.CacheNames;
import vn.elearning.backend_elearing.course.entity.CourseRating;
import vn.elearning.backend_elearing.course.repository.CourseRatingRepository;

@Service
@RequiredArgsConstructor
public class AdminRatingServiceImpl implements AdminRatingService {

    static final int MAX_PAGE_SIZE = 50;

    private final CourseRatingRepository ratingRepository;
    private final AuditLogService auditLogService;

    @Override
    @Transactional(readOnly = true)
    public PageResponse<AdminRatingResponse> getRatings(Boolean hidden, Long courseId, int page, int size) {
        if (page < 1 || size < 1 || size > MAX_PAGE_SIZE) {
            throw new AppException(ErrorCode.INVALID_REQUEST);
        }
        PageRequest pageable = PageRequest.of(page - 1, size,
                Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id")));
        return PageResponse.from(ratingRepository.findForAdmin(hidden, courseId, pageable)
                .map(AdminRatingResponse::from));
    }

    @Override
    @Transactional
    // Đánh giá bị ẩn không tính vào điểm nằm trong danh sách / chi tiết khóa đang cache
    @CacheEvict(cacheNames = {CacheNames.COURSE_LIST, CacheNames.COURSE_DETAIL}, allEntries = true)
    public AdminRatingResponse setHidden(Long ratingId, boolean hidden) {
        CourseRating rating = ratingRepository.findWithUserAndCourse(ratingId)
                .orElseThrow(() -> new AppException(ErrorCode.RATING_NOT_FOUND));
        if (rating.isHidden() != hidden) {
            rating.setHidden(hidden);
            ratingRepository.saveAndFlush(rating);
            auditLogService.record(hidden ? AuditAction.RATING_HIDDEN : AuditAction.RATING_SHOWN,
                    AuditTargetType.RATING, rating.getId(),
                    rating.getUser().getFullName() + " · " + rating.getStars() + " sao · " + rating.getCourse().getTitle());
        }
        return AdminRatingResponse.from(rating);
    }
}
