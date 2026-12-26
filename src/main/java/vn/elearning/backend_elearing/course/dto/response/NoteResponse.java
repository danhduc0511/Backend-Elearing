package vn.elearning.backend_elearing.course.dto.response;

import vn.elearning.backend_elearing.course.entity.Course;
import vn.elearning.backend_elearing.course.entity.Note;
import vn.elearning.backend_elearing.course.enums.NoteTag;

import java.time.Instant;

public record NoteResponse(
        Long id,
        Long courseId,
        String courseTitle,
        Long lessonId,
        String lessonTitle,
        int videoTimestamp,
        String content,
        NoteTag tag,
        Instant createdAt
) {
    // Cần nạp sẵn bài học, chương, khóa học
    public static NoteResponse from(Note note) {
        Course course = note.getLesson().getChapter().getCourse();
        return new NoteResponse(
                note.getId(),
                course.getId(),
                course.getTitle(),
                note.getLesson().getId(),
                note.getLesson().getLessonName(),
                note.getVideoTimestamp(),
                note.getContent(),
                note.getTag(),
                note.getCreatedAt());
    }
}
