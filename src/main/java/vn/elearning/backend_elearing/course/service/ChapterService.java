package vn.elearning.backend_elearing.course.service;

import vn.elearning.backend_elearing.course.dto.request.CreateChapterRequest;
import vn.elearning.backend_elearing.course.dto.request.UpdateChapterRequest;
import vn.elearning.backend_elearing.course.dto.response.ChapterResponse;
import vn.elearning.backend_elearing.course.dto.response.UpdateChapterResponse;

public interface ChapterService {
    ChapterResponse createChapter(CreateChapterRequest request);
    UpdateChapterResponse updateChapter(UpdateChapterRequest request);
    void deleteChapter(Long chapterId);
}



