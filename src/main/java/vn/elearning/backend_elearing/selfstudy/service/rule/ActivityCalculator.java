package vn.elearning.backend_elearing.selfstudy.service.rule;

import vn.elearning.backend_elearing.selfstudy.dto.response.ActivityResponse;
import vn.elearning.backend_elearing.selfstudy.dto.response.ActivityResponse.TodayActivity;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Collection;
import java.util.List;
import java.util.TreeSet;

// Chuỗi ngày học: ngày có hoàn thành ≥ 1 bài học hoặc nộp ≥ 1 bài tập (giờ VN)
public final class ActivityCalculator {

    private ActivityCalculator() {
    }

    public static ActivityResponse calculate(Collection<LocalDate> lessonDays, Collection<LocalDate> submissionDays,
                                             LocalDate today) {
        TreeSet<LocalDate> active = new TreeSet<>(lessonDays);
        active.addAll(submissionDays);

        // Hôm nay chưa học thì chuỗi tính tới hôm qua (chưa đứt tới hết ngày)
        LocalDate day = active.contains(today) ? today : today.minusDays(1);
        int current = 0;
        while (active.contains(day)) {
            current++;
            day = day.minusDays(1);
        }

        int longest = 0;
        int run = 0;
        LocalDate prev = null;
        for (LocalDate d : active) {
            run = prev != null && prev.plusDays(1).equals(d) ? run + 1 : 1;
            longest = Math.max(longest, run);
            prev = d;
        }

        YearMonth month = YearMonth.from(today);
        List<LocalDate> activeDays = active.subSet(month.atDay(1), true, month.atEndOfMonth(), true)
                .stream().toList();
        int lessonsToday = (int) lessonDays.stream().filter(today::equals).count();
        int submissionsToday = (int) submissionDays.stream().filter(today::equals).count();
        return new ActivityResponse(current, longest, new TodayActivity(lessonsToday, submissionsToday),
                month.toString(), activeDays);
    }
}
