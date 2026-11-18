package vn.elearning.backend_elearing.community.dto.request;

import vn.elearning.backend_elearing.community.enums.TargetType;

//pattern Polymorphic Association
public record CreateCommentRequest(
        Long targetId,
        TargetType targetType, //POST /LESSON
        Long parentId, //Trả lời comment trước
        String content
) {

}
