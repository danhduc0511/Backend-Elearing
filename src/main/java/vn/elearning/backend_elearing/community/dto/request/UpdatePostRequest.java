package vn.elearning.backend_elearing.community.dto.request;

import java.util.List;

public record UpdatePostRequest(
        String title,
        String content,
        String linkUrl,
        Boolean pinned,
        List<Long> hashtags,
        List<Long> courses
        ){}
