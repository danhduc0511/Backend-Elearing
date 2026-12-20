package vn.elearning.backend_elearing.selfstudy.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.elearning.backend_elearing.course.repository.LessonRepository;
import vn.elearning.backend_elearing.selfstudy.entity.ReviewItem;
import vn.elearning.backend_elearing.selfstudy.service.model.NewItem;
import vn.elearning.backend_elearing.selfstudy.service.model.StudySnapshot;
import vn.elearning.backend_elearing.selfstudy.repository.ReviewItemRepository;
import vn.elearning.backend_elearing.selfstudy.service.rule.ForgettingScheduler;
import vn.elearning.backend_elearing.selfstudy.service.rule.KnowledgeGapTracer;
import vn.elearning.backend_elearing.selfstudy.service.rule.PracticeGapDetector;
import vn.elearning.backend_elearing.selfstudy.service.rule.ReviewRebalancer;

import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

// Đồng bộ khi học viên mở trang: đóng item đã xong → #1 → #2 → #4 sinh item mới → dàn lịch (#3)
@Service
@RequiredArgsConstructor
public class StudySyncService {

    // Mốc 0 ôn chống quên chỉ xét bài có lần nộp đầu trong 30 ngày gần nhất
    public static final int STAGE_ZERO_WINDOW_DAYS = 30;

    private final ReviewItemRepository reviewItemRepository;
    private final LessonRepository lessonRepository;

    // Trả mọi item của học viên sau khi đồng bộ
    @Transactional
    public List<ReviewItem> sync(StudySnapshot s) {
        List<ReviewItem> items = new ArrayList<>(reviewItemRepository.findByUserId(s.getUserId()));
        List<ReviewItem> pending = open(items, s);

        PracticeGapDetector.closeDone(s, pending);
        KnowledgeGapTracer.closeDone(s, pending);
        List<NewItem> created = new ArrayList<>(ForgettingScheduler.applyRetakes(s, pending));
        created.addAll(PracticeGapDetector.detect(s, items));
        created.addAll(KnowledgeGapTracer.detect(s, items));
        created.addAll(ForgettingScheduler.stageZero(s, items, created,
                s.getNow().minus(STAGE_ZERO_WINDOW_DAYS, ChronoUnit.DAYS)));

        items.addAll(save(created, s.getUserId()));
        ReviewRebalancer.rebalance(open(items, s), s.getToday(), s.dailyLimit(), s.goalCourseIdSet(),
                i -> s.courseOf(i.lessonId()));
        if (s.getGoal() != null) {
            s.getGoal().setLastSyncedAt(s.getNow());
        }
        return items;
    }

    // Lưu item mới; đẩy thay đổi của item cũ xuống trước để item vừa đóng không chặn item mới cùng bài + lý do
    public List<ReviewItem> save(Collection<NewItem> created, Long userId) {
        if (created.isEmpty()) {
            return List.of();
        }
        reviewItemRepository.flush();
        List<ReviewItem> entities = created.stream().map(n -> ReviewItem.builder()
                .userId(userId)
                .lesson(lessonRepository.getReferenceById(n.lessonId()))
                .reason(n.reason())
                .stage((short) n.stage())
                .dueDate(n.dueDate())
                .sourceLesson(n.sourceLessonId() == null ? null : lessonRepository.getReferenceById(n.sourceLessonId()))
                .build()).toList();
        return reviewItemRepository.saveAll(entities);
    }

    // Item đang chờ thuộc khóa còn đăng ký
    public static List<ReviewItem> open(Collection<ReviewItem> items, StudySnapshot s) {
        return items.stream().filter(i -> i.isPending() && s.hasLesson(i.lessonId())).toList();
    }
}
