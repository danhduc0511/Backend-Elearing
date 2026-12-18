package vn.elearning.backend_elearing.exercises.controller;

import vn.elearning.backend_elearing.comon.util.JwtUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.multipart.MultipartFile;
import java.nio.charset.StandardCharsets;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import vn.elearning.backend_elearing.coderunner.service.CodeRunService;
import vn.elearning.backend_elearing.comon.dto.ApiResponse;
import vn.elearning.backend_elearing.comon.dto.PageResponse;
import vn.elearning.backend_elearing.exercises.dto.request.CreateBankQuestionRequest;
import vn.elearning.backend_elearing.exercises.dto.request.UpdateBankQuestionRequest;
import vn.elearning.backend_elearing.exercises.dto.request.VerifyCodeRequest;
import vn.elearning.backend_elearing.exercises.dto.response.BankQuestionResponse;
import vn.elearning.backend_elearing.exercises.dto.response.BankQuestionSummaryResponse;
import vn.elearning.backend_elearing.exercises.dto.response.QuestionCountsResponse;
import vn.elearning.backend_elearing.exercises.dto.response.QuestionImportResponse;
import vn.elearning.backend_elearing.exercises.dto.response.RunCodeResponse;
import vn.elearning.backend_elearing.exercises.enums.QuestionImportType;
import vn.elearning.backend_elearing.exercises.excel.QuestionExcelFormat;
import vn.elearning.backend_elearing.exercises.enums.Difficulty;
import vn.elearning.backend_elearing.exercises.enums.QuestionType;
import vn.elearning.backend_elearing.exercises.service.QuestionBankService;

@RestController
@RequestMapping("/api/v1/question-bank")
@RequiredArgsConstructor
@Tag(name = "Question bank", description = "Ngân hàng câu hỏi theo khóa học")
public class QuestionBankController {
    private final QuestionBankService questionBankService;
    private final CodeRunService codeRunService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Giảng viên thêm câu vào ngân hàng của khóa mình")
    @SecurityRequirement(name = "bearerAuth")
    public ApiResponse<BankQuestionResponse> createQuestion(
            @Valid @RequestBody CreateBankQuestionRequest request, @AuthenticationPrincipal Jwt jwt) {
        return ApiResponse.<BankQuestionResponse>builder()
                .code(HttpStatus.CREATED.value())
                .message("Thêm câu hỏi thành công")
                .data(questionBankService.createQuestion(request, JwtUser.userId(jwt)))
                .build();
    }

    @GetMapping
    @Operation(summary = "Danh sách câu trong ngân hàng, phân trang; lọc theo khóa, chương, bài hoặc câu chưa gắn bài")
    @SecurityRequirement(name = "bearerAuth")
    public ApiResponse<PageResponse<BankQuestionSummaryResponse>> getQuestions(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(required = false) Long courseId,
            @RequestParam(required = false) Long chapterId,
            @RequestParam(required = false) Long lessonId,
            @RequestParam(defaultValue = "false") boolean unassigned,
            @RequestParam(required = false) QuestionType questionType,
            @RequestParam(required = false) Difficulty difficulty,
            @RequestParam(required = false) String tag,
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "createdAt") String sortBy,
            @RequestParam(defaultValue = "desc") String direction) {
        return ApiResponse.success("Lấy danh sách câu hỏi thành công", questionBankService.getQuestions(
                JwtUser.userId(jwt), courseId, chapterId, lessonId, unassigned, questionType, difficulty, tag, keyword, page, size, sortBy, direction));
    }

    @GetMapping("/counts")
    @Operation(summary = "Số câu ngân hàng của khóa theo từng bài, kèm số câu chưa gắn bài")
    @SecurityRequirement(name = "bearerAuth")
    public ApiResponse<QuestionCountsResponse> countQuestions(
            @RequestParam Long courseId, @AuthenticationPrincipal Jwt jwt) {
        return ApiResponse.success("Lấy số câu hỏi thành công",
                questionBankService.countQuestions(courseId, JwtUser.userId(jwt)));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Chi tiết câu hỏi kèm đáp án")
    @SecurityRequirement(name = "bearerAuth")
    public ApiResponse<BankQuestionResponse> getQuestion(@PathVariable("id") Long id, @AuthenticationPrincipal Jwt jwt) {
        return ApiResponse.success("Lấy chi tiết câu hỏi thành công", questionBankService.getQuestion(id, JwtUser.userId(jwt)));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Sửa câu hỏi; bị chặn nếu câu nằm trong đề đã xuất bản")
    @SecurityRequirement(name = "bearerAuth")
    public ApiResponse<BankQuestionResponse> updateQuestion(
            @PathVariable("id") Long id,
            @Valid @RequestBody UpdateBankQuestionRequest request,
            @AuthenticationPrincipal Jwt jwt) {
        return ApiResponse.success("Cập nhật câu hỏi thành công",
                questionBankService.updateQuestion(id, request, JwtUser.userId(jwt)));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Xóa mềm câu hỏi khỏi ngân hàng; đề đang chứa câu vẫn dùng được")
    @SecurityRequirement(name = "bearerAuth")
    public ApiResponse<Void> deleteQuestion(@PathVariable("id") Long id, @AuthenticationPrincipal Jwt jwt) {
        questionBankService.deleteQuestion(id, JwtUser.userId(jwt));
        return ApiResponse.success("Xóa câu hỏi thành công", null);
    }

    @PostMapping("/code/verify")
    @Operation(summary = "Chạy lời giải mẫu của câu lập trình đang soạn qua mọi test, không lưu")
    @SecurityRequirement(name = "bearerAuth")
    public ApiResponse<RunCodeResponse> verifyCode(
            @Valid @RequestBody VerifyCodeRequest request, @AuthenticationPrincipal Jwt jwt) {
        return ApiResponse.success("Chạy lời giải mẫu xong", codeRunService.verify(request, JwtUser.userId(jwt)));
    }

    @GetMapping("/import/template")
    @Operation(summary = "Tải file Excel mẫu để import câu hỏi theo loại: CHOICE (trắc nghiệm), ESSAY (tự luận), CODE (lập trình)")
    @SecurityRequirement(name = "bearerAuth")
    public ResponseEntity<byte[]> downloadImportTemplate(
            @RequestParam QuestionImportType type, @AuthenticationPrincipal Jwt jwt) {
        JwtUser.userId(jwt);
        ContentDisposition disposition = ContentDisposition.attachment()
                .filename(QuestionExcelFormat.templateFileName(type), StandardCharsets.UTF_8)
                .build();
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(QuestionExcelFormat.CONTENT_TYPE))
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .body(questionBankService.getImportTemplate(type));
    }

    @PostMapping(value = "/import", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Import câu hỏi từ Excel theo loại (CHOICE, ESSAY, CODE) vào ngân hàng của khóa (và bài nếu có); một dòng lỗi thì không lưu câu nào")
    @SecurityRequirement(name = "bearerAuth")
    public ApiResponse<QuestionImportResponse> importQuestions(
            @RequestParam Long courseId,
            @RequestParam(required = false) Long lessonId,
            @RequestParam QuestionImportType type,
            @RequestParam("file") MultipartFile file,
            @AuthenticationPrincipal Jwt jwt) {
        return ApiResponse.<QuestionImportResponse>builder()
                .code(HttpStatus.CREATED.value())
                .message("Import câu hỏi thành công")
                .data(questionBankService.importQuestions(courseId, lessonId, type, file, JwtUser.userId(jwt)))
                .build();
    }
}
