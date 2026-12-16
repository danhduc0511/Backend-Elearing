package vn.elearning.backend_elearing.exercises.dto.response;

import vn.elearning.backend_elearing.exercises.enums.CodeLanguage;

// API 119: ngôn ngữ đang chạy được trên máy chấm
public record CodeLanguageResponse(CodeLanguage id, String name, String version) {
}
