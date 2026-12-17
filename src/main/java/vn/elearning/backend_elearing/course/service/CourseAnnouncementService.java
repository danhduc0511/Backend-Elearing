package vn.elearning.backend_elearing.course.service;

import vn.elearning.backend_elearing.comon.dto.PageResponse;
import vn.elearning.backend_elearing.course.dto.request.CreateAnnouncementRequest;
import vn.elearning.backend_elearing.course.dto.response.AnnouncementResponse;

public interface CourseAnnouncementService {

    /** Gửi thông báo cho học viên ACTIVE của khóa mình (trong app + email). */
    AnnouncementResponse send(Long courseId, Long teacherId, CreateAnnouncementRequest request);

    /** Thông báo mình đã gửi, mới nhất trước; courseId null = mọi khóa. */
    PageResponse<AnnouncementResponse> getSent(Long teacherId, Long courseId, int page, int size);
}
