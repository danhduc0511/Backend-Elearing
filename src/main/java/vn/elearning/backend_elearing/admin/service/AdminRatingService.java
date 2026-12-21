package vn.elearning.backend_elearing.admin.service;

import vn.elearning.backend_elearing.admin.dto.response.AdminRatingResponse;
import vn.elearning.backend_elearing.comon.dto.PageResponse;

public interface AdminRatingService {

    PageResponse<AdminRatingResponse> getRatings(Boolean hidden, Long courseId, int page, int size);

    AdminRatingResponse setHidden(Long ratingId, boolean hidden);
}
