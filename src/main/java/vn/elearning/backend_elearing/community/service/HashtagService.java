package vn.elearning.backend_elearing.community.service;

import vn.elearning.backend_elearing.community.dto.request.CreateHashtagRequest;
import vn.elearning.backend_elearing.community.dto.response.HashtagResponse;

import java.util.List;

public interface HashtagService {
    HashtagResponse createHashtag(CreateHashtagRequest request);
    void deleteHashtag(Long id);

    List<HashtagResponse> getAllHashtags();
}
