package vn.elearning.backend_elearing.community.dto.request;

import vn.elearning.backend_elearing.community.entity.Hashtag;

import java.util.List;


public record CreatePostRequest(
        String title, //bat nuoc
        String content,//bat buoc
        String linkUrl,
        Boolean isPinned, //null -> false
        List<Long> hashtags, //Có ít nhất 1 tag
        List<Long> courses //Đăng ít nhất 1 khóa học
) {
}
