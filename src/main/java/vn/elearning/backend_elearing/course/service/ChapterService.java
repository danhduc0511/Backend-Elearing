package vn.elearning.backend_elearing.course.service;

import vn.elearning.backend_elearing.course.dto.request.CreateChapterRequest;
import vn.elearning.backend_elearing.course.dto.request.UpdateChapterRequest;
import vn.elearning.backend_elearing.course.dto.response.ChapterLessonsResponse;
import vn.elearning.backend_elearing.course.dto.response.ChapterResponse;

import java.util.List;
import vn.elearning.backend_elearing.course.dto.response.UpdateChapterResponse;

public interface ChapterService {
    ChapterResponse createChapter(CreateChapterRequest request);
    UpdateChapterResponse updateChapter(UpdateChapterRequest request);
    void deleteChapter(Long chapterId);
    List<ChapterLessonsResponse> getChaptersWithLessons(Long courseId, Long userId);
}



