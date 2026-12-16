package vn.elearning.backend_elearing.exercises.dto.response;

public record TestCaseDetail(String id, int orderIndex, String input, String expectedOutput, boolean sample) {
}
