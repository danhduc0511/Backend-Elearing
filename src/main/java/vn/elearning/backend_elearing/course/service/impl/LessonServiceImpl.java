package vn.elearning.backend_elearing.course.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;
import vn.elearning.backend_elearing.course.dto.request.CreateLessonRequest;
import vn.elearning.backend_elearing.course.dto.request.UpdateLessonRequest;
import vn.elearning.backend_elearing.course.dto.response.CreateLessonResponse;
import vn.elearning.backend_elearing.course.dto.response.LessonDetailResponse;
import vn.elearning.backend_elearing.course.entity.Chapter;
import vn.elearning.backend_elearing.course.entity.Lesson;
import vn.elearning.backend_elearing.course.repository.ChapterRepository;
import vn.elearning.backend_elearing.course.repository.LessonRepository;
import vn.elearning.backend_elearing.course.service.LessonService;

import java.util.List;


@RequiredArgsConstructor
@Service
public class LessonServiceImpl implements LessonService {
    private final LessonRepository lessonRepository;
    private final ChapterRepository chapterRepository;
    @Override
    public CreateLessonResponse createLesson(CreateLessonRequest request) {
        Chapter chapter = chapterRepository.findById(request.ChapterId())
                .orElseThrow(() -> new AppException(ErrorCode.CHAPTER_NOT_FOUND));
        int order = (int)lessonRepository.countByChapterId(request.ChapterId()) + 1;
        Lesson lesson = Lesson.builder()
                .chapter(chapter)
                .lessonName(request.title())
                .description(request.description())
                .lessonType(request.lessonType())
                .videoKey(request.videoKey())
                .orderIndex(order)
                .markdownContent(request.markdownContent())
                .isFree(request.isFreePreview()!=null ? request.isFreePreview() : false)
                .chapter(chapter)
                .build();
        Lesson savedLesson = lessonRepository.save(lesson);
        return toCreateLessonResponse(savedLesson);
    }

    @Override
    public List<LessonDetailResponse> getAllLessonByChapterId(Long chapterId) {
        List<Lesson> lessons = lessonRepository.findByChapterId(chapterId);
        return lessons.stream()
                .map(this::toLessonDetailResponse)
                .toList();
    }

    @Override
    @Transactional
    public LessonDetailResponse updateLesson(UpdateLessonRequest request) {
        //1. Lấy bài học cần cập nhật
        Lesson lesson = lessonRepository.findById(request.lessonId())
                .orElseThrow(() -> new AppException(ErrorCode.LESSON_NOT_FOUND));

        //2. Cập nhật thông tin bài học(Null = không cập nhật)
        if (request.title() != null) {
            lesson.setLessonName(request.title().strip());
        }
        if (request.description() != null) {
            lesson.setDescription(request.description());
        }
        if (request.videoKey() != null) {
            lesson.setVideoKey(request.videoKey());
        }
        if (request.lessonType() != null) {
            lesson.setLessonType(request.lessonType());
        }
        if (request.durationSecond() != null) {
            lesson.setDurationSeconds(request.durationSecond());
        }
        if (request.isFreePreview() != null) {
            lesson.setIsFree(request.isFreePreview());
        }
        if (request.markdownContent() != null) {
            lesson.setMarkdownContent(request.markdownContent());
        }

        //3.Lưu lại vào CSDL
        Lesson savedLesson = lessonRepository.save(lesson);
        //4. Map sang LessonDetailResponse
        return toLessonDetailResponse(savedLesson);
    }

    @Override
    public LessonDetailResponse getLessonById(Long lessonId) {
        //1. Lấy Lesson cần tìm
        Lesson lesson = lessonRepository.findById(lessonId)
                .orElseThrow(() -> new AppException(ErrorCode.LESSON_NOT_FOUND));
        //2. Map sang LessonDetail
        return toLessonDetailResponse(lesson);
    }

    @Override
    public void deleteLesson(Long lessonId) {
        Lesson lesson = lessonRepository.findById(lessonId)
                .orElseThrow(() -> new AppException(ErrorCode.LESSON_NOT_FOUND));
        lessonRepository.delete(lesson);
    }
    private CreateLessonResponse toCreateLessonResponse(Lesson lesson) {
        return CreateLessonResponse.builder()
                .id(lesson.getId().toString())
                .name(lesson.getLessonName())
                .isFree(lesson.getIsFree())
                .lessonType(lesson.getLessonType())
                .isCompleted(false)
                .build();
    }
    private LessonDetailResponse toLessonDetailResponse(Lesson lesson) {
        return LessonDetailResponse.builder()
                .id(lesson.getId().toString())
                .name(lesson.getLessonName())
                .markdownContent(lesson.getMarkdownContent())
                .videoKey(lesson.getVideoKey())
                .isFree(lesson.getIsFree())
                .canAccess(Boolean.TRUE.equals(lesson.getIsFree()))
                .lessonType(lesson.getLessonType())
                .isCompleted(false)
                .build();
    }


}
