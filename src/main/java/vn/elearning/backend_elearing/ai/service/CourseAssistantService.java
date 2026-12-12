package vn.elearning.backend_elearing.ai.service;

import vn.elearning.backend_elearing.ai.dto.request.CourseAssistantChatRequest;
import vn.elearning.backend_elearing.ai.dto.response.CourseAssistantChatResponse;
import vn.elearning.backend_elearing.ai.dto.response.CourseAssistantStarterResponse;

// Trợ lý AI tìm khóa học cho học viên
public interface CourseAssistantService {

    CourseAssistantStarterResponse starter(Long userId);

    CourseAssistantChatResponse chat(Long userId, CourseAssistantChatRequest request);
}
