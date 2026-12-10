package vn.elearning.backend_elearing.community.service.impl;

import lombok.RequiredArgsConstructor;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;
import vn.elearning.backend_elearing.community.dto.request.CreateHashtagRequest;
import vn.elearning.backend_elearing.community.dto.response.HashtagResponse;
import vn.elearning.backend_elearing.community.entity.Hashtag;
import vn.elearning.backend_elearing.community.repository.HashtagRepository;
import vn.elearning.backend_elearing.community.service.HashtagService;

import java.util.List;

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
        try {
            hashtag = hashtagRepository.save(hashtag);
        } catch (DataIntegrityViolationException exception) {
            // Hai request tạo trùng cùng lúc: vượt qua existsByName nhưng vướng unique ở DB
            if (isDuplicateName(exception)) {
                throw new AppException(ErrorCode.HASHTAG_ALREADY_EXISTS);
            }
            throw exception;
        }
        return HashtagResponse.builder()
                .id(hashtag.getId())
                .name(hashtag.getName())
                .build();
    }
    private boolean isDuplicateName(DataIntegrityViolationException exception) {
        return exception.getCause() instanceof ConstraintViolationException violation
                && "uk_hashtags_name".equalsIgnoreCase(violation.getConstraintName());
    }

    @Override
    @Transactional(readOnly = true)
    public List<HashtagResponse> getAllHashtags() {
        return hashtagRepository.findAll(Sort.by("name").ascending()).stream()
                .map(hashtag -> HashtagResponse.builder()
                        .id(hashtag.getId())
                        .name(hashtag.getName())
                        .build())
                .toList();
    }

    @Transactional
    public void deleteHashtag(Long id) {
        hashtagRepository.deleteById(id);
    }
}
