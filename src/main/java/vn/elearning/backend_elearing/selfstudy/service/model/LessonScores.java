package vn.elearning.backend_elearing.selfstudy.service.model;

import vn.elearning.backend_elearing.exercises.enums.ExerciseType;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.function.Predicate;

// Điểm bài học = trung bình tỉ lệ điểm của lần nộp mới nhất từng bài tập trong bài
public final class LessonScores {

    public static final double WEAK = 0.60;
    public static final double GOOD = 0.80;

    private final Map<Long, List<Attempt>> byExercise = new HashMap<>();
    private final Map<Long, List<Attempt>> byLesson = new HashMap<>();

    public LessonScores(Collection<Attempt> attempts) {
        Comparator<Attempt> bySubmit = Comparator.comparing(Attempt::submittedAt);
        for (Attempt a : attempts) {
            if (a.submittedAt() == null || a.ratio().isEmpty()) {
                continue;
            }
            byExercise.computeIfAbsent(a.exerciseId(), k -> new ArrayList<>()).add(a);
            byLesson.computeIfAbsent(a.lessonId(), k -> new ArrayList<>()).add(a);
        }
        byExercise.values().forEach(list -> list.sort(bySubmit));
        byLesson.values().forEach(list -> list.sort(bySubmit));
    }

    // Lượt của một bài tập, cũ trước
    public List<Attempt> attemptsOfExercise(Long exerciseId) {
        return byExercise.getOrDefault(exerciseId, List.of());
    }

    // Lượt của một bài học, cũ trước
    public List<Attempt> attemptsOfLesson(Long lessonId) {
        return byLesson.getOrDefault(lessonId, List.of());
    }

    public Collection<Long> exerciseIds() {
        return byExercise.keySet();
    }

    public Collection<Long> lessonIds() {
        return byLesson.keySet();
    }

    public Optional<Attempt> first(Long lessonId) {
        List<Attempt> list = attemptsOfLesson(lessonId);
        return list.isEmpty() ? Optional.empty() : Optional.of(list.get(0));
    }

    public Optional<Attempt> latest(Long lessonId) {
        List<Attempt> list = attemptsOfLesson(lessonId);
        return list.isEmpty() ? Optional.empty() : Optional.of(list.get(list.size() - 1));
    }

    public OptionalDouble lessonPercent(Long lessonId) {
        return average(lessonId, a -> true);
    }

    public OptionalDouble codingPercent(Long lessonId) {
        return average(lessonId, a -> a.type() == ExerciseType.CODING);
    }

    public OptionalDouble quizPercent(Long lessonId) {
        return average(lessonId, a -> a.type() == ExerciseType.MULTIPLE_CHOICE);
    }

    // Tỉ lệ lần nộp mới nhất của một bài tập
    public OptionalDouble exercisePercent(Long exerciseId) {
        List<Attempt> list = attemptsOfExercise(exerciseId);
        return list.isEmpty() ? OptionalDouble.empty() : list.get(list.size() - 1).ratio();
    }

    private OptionalDouble average(Long lessonId, Predicate<Attempt> filter) {
        Map<Long, Attempt> latest = new HashMap<>();
        for (Attempt a : attemptsOfLesson(lessonId)) {
            if (filter.test(a)) {
                latest.put(a.exerciseId(), a); // danh sách cũ trước nên lượt sau đè lượt trước
            }
        }
        return latest.values().stream().mapToDouble(a -> a.ratio().getAsDouble()).average();
    }
}
