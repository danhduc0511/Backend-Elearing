package vn.elearning.backend_elearing.mistakes.service;

import vn.elearning.backend_elearing.exercises.enums.Difficulty;
import vn.elearning.backend_elearing.personalization.service.MasteryCalculator;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Chọn câu cho bộ ôn tập, tối đa {@link #MAX_QUESTIONS} câu. Thuần Java, không đụng DB.
 * <ol>
 *   <li>Câu chưa sửa còn trong ngân hàng và là trắc nghiệm, sai gần đây trước.</li>
 *   <li>Còn chỗ: câu cùng chủ đề với các câu chưa sửa (bỏ "Chưa phân loại"), chưa từng làm,
 *       độ khó không cao hơn câu sai khó nhất của chủ đề đó; dễ trước.</li>
 * </ol>
 */
public final class PracticeSetBuilder {

    public static final int MAX_QUESTIONS = 10;

    private PracticeSetBuilder() {
    }

    /** Câu đang sai (mọi loại câu, kể cả đã xóa), theo thứ tự ưu tiên. */
    public record Target(Long questionId, String tag, Difficulty difficulty) {
    }

    /** Câu trắc nghiệm chưa xóa trong ngân hàng của khóa. */
    public record Candidate(Long questionId, String tag, Difficulty difficulty) {
    }

    /** @param tagFilter chủ đề cần ôn, null là mọi chủ đề */
    public static List<Long> build(List<Target> openMistakes, List<Candidate> bank, Set<Long> attempted,
                                   String tagFilter) {
        String filter = tagFilter == null || tagFilter.isBlank() ? null : MasteryCalculator.normalizeTag(tagFilter);
        Map<Long, Candidate> bankById = bank.stream()
                .collect(Collectors.toMap(Candidate::questionId, Function.identity(), (a, b) -> a, LinkedHashMap::new));
        List<Target> targets = openMistakes.stream()
                .filter(t -> filter == null || filter.equals(MasteryCalculator.normalizeTag(t.tag())))
                .toList();

        Set<Long> picked = new LinkedHashSet<>();
        for (Target target : targets) {
            if (picked.size() >= MAX_QUESTIONS) {
                return List.copyOf(picked);
            }
            if (bankById.containsKey(target.questionId())) {
                picked.add(target.questionId());
            }
        }

        // Độ khó trần theo chủ đề, giữ thứ tự chủ đề của câu sai gần đây nhất
        Map<String, Difficulty> ceilings = new LinkedHashMap<>();
        for (Target target : targets) {
            String tag = MasteryCalculator.normalizeTag(target.tag());
            if (tag.equals(MasteryCalculator.UNTAGGED)) {
                continue;
            }
            Difficulty d = target.difficulty() == null ? Difficulty.HARD : target.difficulty();
            ceilings.merge(tag, d, (a, b) -> a.compareTo(b) >= 0 ? a : b);
        }

        for (Map.Entry<String, Difficulty> entry : ceilings.entrySet()) {
            List<Candidate> similar = new ArrayList<>();
            for (Candidate c : bankById.values()) {
                if (entry.getKey().equals(MasteryCalculator.normalizeTag(c.tag()))
                        && !attempted.contains(c.questionId())
                        && !picked.contains(c.questionId())
                        && (c.difficulty() == null || c.difficulty().compareTo(entry.getValue()) <= 0)) {
                    similar.add(c);
                }
            }
            similar.sort(Comparator.comparing(Candidate::difficulty, Comparator.nullsLast(Comparator.naturalOrder()))
                    .thenComparing(Candidate::questionId));
            for (Candidate c : similar) {
                if (picked.size() >= MAX_QUESTIONS) {
                    return List.copyOf(picked);
                }
                picked.add(c.questionId());
            }
        }
        return List.copyOf(picked);
    }
}
