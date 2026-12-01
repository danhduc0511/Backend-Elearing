package vn.elearning.backend_elearing.exercises.repository;

// Kết quả query thống kê; avgScore null khi chưa có lượt nào
public interface SubmissionStatistics {

    Number getTotalSubmissions();

    Number getTotalQuestions();

    Number getTotalCorrect();

    Number getAvgScore();

    Number getPerfectScores();
}
