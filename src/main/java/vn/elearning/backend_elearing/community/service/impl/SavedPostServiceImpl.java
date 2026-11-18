package vn.elearning.backend_elearing.community.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.elearning.backend_elearing.community.dto.response.SavedPostResponse;
import vn.elearning.backend_elearing.community.entity.Post;
import vn.elearning.backend_elearing.community.entity.SavedPost;
import vn.elearning.backend_elearing.community.repository.PostRepository;
import vn.elearning.backend_elearing.community.repository.SavedPostRepository;
import vn.elearning.backend_elearing.community.service.SavedPostService;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;
import vn.elearning.backend_elearing.user.entity.User;
import vn.elearning.backend_elearing.user.repository.UserRepository;

@Service
@RequiredArgsConstructor
public class SavedPostServiceImpl implements SavedPostService {
    private final SavedPostRepository savedPostRepository;
    private final UserRepository userRepository;
    private final PostRepository postRepository;

    @Override
    @Transactional
    public SavedPostResponse savePost(Long userId, Long postId) {
        //1. Lấy người dùng và bài viết cần lưu.
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new AppException(ErrorCode.USER_NOT_FOUND));
        Post post = postRepository.findById(postId)
                .orElseThrow(() -> new AppException(ErrorCode.POST_NOT_FOUND));

        //2. Chỉ thêm bản ghi khi người dùng chưa lưu bài viết.
        if (!savedPostRepository.existsByUserIdAndPostId(userId, postId)) {
            savedPostRepository.save(SavedPost.builder()
                    .user(user)
                    .post(post)
                    .build());
        }

        //3. Trả thông tin người dùng và bài viết đã lưu.
        return SavedPostResponse.builder()
                .userId(userId)
                .postId(postId)
                .build();
    }

    @Override
    @Transactional
    public void unsavePost(Long userId, Long postId) {
        //1. Bỏ lưu bài viết theo đúng người dùng và bài viết được yêu cầu.
        savedPostRepository.deleteByUserIdAndPostId(userId, postId);
    }
}
