package vn.elearning.backend_elearing.selfstudy.service.rule;

import vn.elearning.backend_elearing.selfstudy.dto.response.IdTitle;
import vn.elearning.backend_elearing.selfstudy.dto.response.RoadmapResponse;
import vn.elearning.backend_elearing.selfstudy.dto.response.RoadmapResponse.ChapterItem;
import vn.elearning.backend_elearing.selfstudy.enums.ChapterStatus;
import vn.elearning.backend_elearing.selfstudy.service.model.LessonInfo;
import vn.elearning.backend_elearing.selfstudy.service.model.ProgressInfo;
import vn.elearning.backend_elearing.selfstudy.service.model.StudySnapshot;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

// Lộ trình một khóa: chương DONE (xong hết bài) / CURRENT (chương đầu tiên chưa xong) / TODO
public final class RoadmapBuilder {

    private RoadmapBuilder() {
    }

    // Khóa có bài học được mở gần nhất; chưa mở bài nào thì khóa đăng ký gần nhất
    public static Optional<Long> defaultCourse(StudySnapshot s) {
        Optional<Long> recent = s.getProgress().values().stream()
                .filter(p -> p.updatedAt() != null && s.hasLesson(p.lessonId()))
                .max(Comparator.comparing(ProgressInfo::updatedAt, Comparator.<Instant>naturalOrder()))
                .map(p -> s.courseOf(p.lessonId()));
        return recent.or(() -> s.getCourseTitles().keySet().stream().findFirst());
    }

    public static RoadmapResponse build(StudySnapshot s, Long courseId) {
        Map<Long, List<LessonInfo>> byChapter = new LinkedHashMap<>();
        for (LessonInfo l : s.lessonsOf(courseId)) {
            byChapter.computeIfAbsent(l.chapterId(), k -> new ArrayList<>()).add(l);
        }
        List<ChapterItem> chapters = new ArrayList<>();
        IdTitle current = null;
        int completed = 0;
        int total = 0;
        boolean currentAssigned = false;
        for (List<LessonInfo> lessons : byChapter.values()) {
            int done = 0;
            for (LessonInfo l : lessons) {
                if (s.isCompleted(l.id())) {
                    done++;
                } else if (current == null) {
                    current = new IdTitle(l.id(), l.title());
                }
            }
            ChapterStatus status;
            if (done == lessons.size()) {
                status = ChapterStatus.DONE;
            } else if (!currentAssigned) {
                status = ChapterStatus.CURRENT;
                currentAssigned = true;
            } else {
                status = ChapterStatus.TODO;
            }
            LessonInfo first = lessons.get(0);
            chapters.add(new ChapterItem(first.chapterId(), first.chapterTitle(), done, lessons.size(), status));
            completed += done;
            total += lessons.size();
        }
        return new RoadmapResponse(new IdTitle(courseId, s.getCourseTitles().get(courseId)),
                completed, total, current, chapters);
    }
}
