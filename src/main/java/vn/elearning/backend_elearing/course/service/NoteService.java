package vn.elearning.backend_elearing.course.service;

import vn.elearning.backend_elearing.course.dto.request.CreateNoteRequest;
import vn.elearning.backend_elearing.course.dto.request.UpdateNoteRequest;
import vn.elearning.backend_elearing.course.dto.response.NoteResponse;

import java.util.List;

/** Ghi chú cá nhân theo bài học; mỗi người chỉ thấy và sửa ghi chú của mình. */
public interface NoteService {
    /** Mới nhất trước; courseId null thì lấy mọi khóa, limit null thì lấy hết. */
    List<NoteResponse> getMine(Long userId, Long courseId, Integer limit);
    /** Chỉ người xem được nội dung bài học. */
    NoteResponse create(Long userId, CreateNoteRequest request);
    NoteResponse update(Long userId, Long noteId, UpdateNoteRequest request);
    void delete(Long userId, Long noteId);
}
