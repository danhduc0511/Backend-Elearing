package vn.elearning.backend_elearing.course.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;
import vn.elearning.backend_elearing.course.dto.request.CreateChapterRequest;
import vn.elearning.backend_elearing.course.dto.request.UpdateChapterRequest;
import vn.elearning.backend_elearing.course.dto.response.ChapterResponse;
import vn.elearning.backend_elearing.course.dto.response.UpdateChapterResponse;
import vn.elearning.backend_elearing.course.entity.Chapter;
import vn.elearning.backend_elearing.course.entity.Course;
import vn.elearning.backend_elearing.course.repository.ChapterRepository;
import vn.elearning.backend_elearing.course.repository.CourseRepository;
import vn.elearning.backend_elearing.course.service.ChapterService;
import vn.elearning.backend_elearing.user.entity.User;
import vn.elearning.backend_elearing.user.enums.UserRole;
import vn.elearning.backend_elearing.user.enums.UserStatus;
import vn.elearning.backend_elearing.user.repository.UserRepository;

@Service
@RequiredArgsConstructor
public class ChapterServiceImpl implements ChapterService {
    private final ChapterRepository chapterRepository;
    private final CourseRepository courseRepository;
    private final UserRepository userRepository;

    @Override
    @Transactional
    public ChapterResponse createChapter(CreateChapterRequest request) {
        // Kiểm tra khóa học có tồn tại trong hệ thống không
        Course course = courseRepository.findById(request.courseId())
                .orElseThrow(() -> new AppException(ErrorCode.COURSE_NOT_FOUND));

        // Tự động tính orderIndex tiếp theo: đếm số chương hiện có + 1
        int orderIndex = (int) chapterRepository.countByCourseId(course.getId()) + 1;

        Chapter chapter = Chapter.builder()
                .chapterName(request.title().strip())
                .description(request.description())
                .orderIndex(orderIndex)
                .course(course)
                .build();

        Chapter savedChapter = chapterRepository.save(chapter);
        return ChapterResponse.builder()
                .id(savedChapter.getId())
                .orderIndex(orderIndex)
                .chapterName(savedChapter.getChapterName())
                .description(savedChapter.getDescription())
                .build();
    }

    @Override
    @Transactional
    public UpdateChapterResponse updateChapter(UpdateChapterRequest request) {

        Chapter chapter = chapterRepository.findById(request.chapterId())
                .orElseThrow(() -> new AppException(ErrorCode.CHAPTER_NOT_FOUND));

        if (request.title() != null) {
            chapter.setChapterName(request.title().strip());
        }

        if (request.description() != null) {
            chapter.setDescription(request.description());
        }

        Chapter savedChapter = chapterRepository.saveAndFlush(chapter);
        return UpdateChapterResponse.builder()
                .id(savedChapter.getId())
                .title(savedChapter.getChapterName())
                .description(savedChapter.getDescription())
                .createdAt(savedChapter.getCreatedAt())
                .updatedAt(savedChapter.getUpdatedAt())
                .build();
    }

    @Override
    public void deleteChapter(Long chapterId) {
        Chapter chapter = chapterRepository.findById(chapterId)
                .orElseThrow(() -> new AppException(ErrorCode.CHAPTER_NOT_FOUND));

        chapterRepository.delete(chapter);
    }
}
