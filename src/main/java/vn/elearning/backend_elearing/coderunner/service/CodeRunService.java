package vn.elearning.backend_elearing.coderunner.service;

import vn.elearning.backend_elearing.exercises.dto.request.RunCodeRequest;
import vn.elearning.backend_elearing.exercises.dto.request.VerifyCodeRequest;
import vn.elearning.backend_elearing.exercises.dto.response.CodeLanguageResponse;
import vn.elearning.backend_elearing.exercises.dto.response.RunCodeResponse;

import java.util.List;

public interface CodeRunService {

    // API 119
    List<CodeLanguageResponse> getLanguages(Long userId);

    // API 120
    RunCodeResponse verify(VerifyCodeRequest request, Long userId);

    // API 121: học viên chạy thử một câu trong lượt đang làm
    RunCodeResponse runInSubmission(Long submissionId, RunCodeRequest request, Long userId);

    // API 122: giảng viên chạy thử một câu khi làm thử đề của mình
    RunCodeResponse runInPreview(Long exerciseId, RunCodeRequest request, Long userId);
}
