package vn.elearning.backend_elearing.community.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import vn.elearning.backend_elearing.comon.dto.ApiResponse;
import vn.elearning.backend_elearing.community.dto.request.CreateHashtagRequest;
import vn.elearning.backend_elearing.community.dto.response.HashtagResponse;
import vn.elearning.backend_elearing.community.service.HashtagService;

import java.util.List;

@RestController
@RequestMapping("/api/v1/hashtags")
@RequiredArgsConstructor
@Tag(name = "Hashtag", description = "Hashtag management")
public class HashtagController {
    private final HashtagService hashtagService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Create a new hashtag")
    public ApiResponse<HashtagResponse> createHashtag(
            @Valid @RequestBody CreateHashtagRequest request) {
        HashtagResponse response = hashtagService.createHashtag(request);
        return ApiResponse.<HashtagResponse>builder()
                .code(HttpStatus.CREATED.value())
                .message("Tạo hashtag thành công")
                .data(response)
                .build();
    }

    @GetMapping
    @Operation(summary = "Get all hashtags")
    public ApiResponse<List<HashtagResponse>> getAllHashtags() {
        return ApiResponse.success("Lấy danh sách hashtag thành công", hashtagService.getAllHashtags());
    }

}
