package vn.elearning.backend_elearing.course.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;
import vn.elearning.backend_elearing.course.dto.request.CreateNoteRequest;
import vn.elearning.backend_elearing.course.dto.request.UpdateNoteRequest;
import vn.elearning.backend_elearing.course.dto.response.NoteResponse;
import vn.elearning.backend_elearing.course.entity.Lesson;
import vn.elearning.backend_elearing.course.entity.Note;
import vn.elearning.backend_elearing.course.repository.NoteRepository;
import vn.elearning.backend_elearing.course.service.LessonService;
import vn.elearning.backend_elearing.course.service.NoteService;
import vn.elearning.backend_elearing.user.entity.User;
import vn.elearning.backend_elearing.user.repository.UserRepository;

import java.util.List;

@Service
@RequiredArgsConstructor
public class NoteServiceImpl implements NoteService {

    private final NoteRepository noteRepository;
    private final LessonService lessonService;
    private final UserRepository userRepository;

    @Override
    @Transactional(readOnly = true)
    public List<NoteResponse> getMine(Long userId, Long courseId, Integer limit) {
        Pageable pageable = limit == null ? Pageable.unpaged() : PageRequest.of(0, limit);
        return noteRepository.findMine(userId, courseId, pageable).stream()
                .map(NoteResponse::from)
                .toList();
    }

    @Override
    @Transactional
    public NoteResponse create(Long userId, CreateNoteRequest request) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new AppException(ErrorCode.UNAUTHENTICATED));
        Lesson lesson = lessonService.getViewableLesson(request.lessonId(), userId);
        return NoteResponse.from(noteRepository.save(Note.builder()
                .user(user)
                .lesson(lesson)
                .videoTimestamp(request.videoTimestamp())
                .content(request.content().strip())
                .tag(request.tag())
                .build()));
    }

    // Không kiểm tra lại ghi danh: ghi danh bị hủy vẫn giữ được ghi chú cũ
    @Override
    @Transactional
    public NoteResponse update(Long userId, Long noteId, UpdateNoteRequest request) {
        Note note = findMine(userId, noteId);
        note.setContent(request.content().strip());
        note.setTag(request.tag());
        return NoteResponse.from(noteRepository.save(note));
    }

    @Override
    @Transactional
    public void delete(Long userId, Long noteId) {
        noteRepository.delete(findMine(userId, noteId));
    }

    // Ghi chú của người khác cũng báo không tìm thấy
    private Note findMine(Long userId, Long noteId) {
        return noteRepository.findMineById(noteId, userId)
                .orElseThrow(() -> new AppException(ErrorCode.NOTE_NOT_FOUND));
    }
}
