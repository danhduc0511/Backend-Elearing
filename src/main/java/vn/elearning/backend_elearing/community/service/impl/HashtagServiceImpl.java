package vn.elearning.backend_elearing.community.service.impl;

import lombok.RequiredArgsConstructor;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;
import vn.elearning.backend_elearing.community.dto.request.CreateHashtagRequest;
import vn.elearning.backend_elearing.community.dto.response.HashtagResponse;
import vn.elearning.backend_elearing.community.entity.Hashtag;
import vn.elearning.backend_elearing.community.repository.HashtagRepository;
import vn.elearning.backend_elearing.community.service.HashtagService;

@Service
@RequiredArgsConstructor
public class HashtagServiceImpl implements HashtagService {
    private final HashtagRepository hashtagRepository;

    @Override
    @Transactional
    public HashtagResponse createHashtag(CreateHashtagRequest request) {
        String name = request.name().strip();
        if (hashtagRepository.existsByName(name)) {
            throw new AppException(ErrorCode.HASHTAG_ALREADY_EXISTS);
        }
        Hashtag hashtag = Hashtag.builder().name(name).build();
        hashtag = hashtagRepository.save(hashtag);
        return HashtagResponse.builder()
                .id(hashtag.getId())
                .name(hashtag.getName())
                .build();
    }
    @Transactional
    public void deleteHashtag(Long id) {
        hashtagRepository.deleteById(id);
    }
}
