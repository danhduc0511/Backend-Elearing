package vn.elearning.backend_elearing.admin.controller;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import vn.elearning.backend_elearing.admin.dto.request.CreateCategoryRequest;
import vn.elearning.backend_elearing.admin.dto.request.UpdateCategoryRequest;
import vn.elearning.backend_elearing.admin.dto.response.AdminCategoryResponse;
import vn.elearning.backend_elearing.admin.service.AdminCategoryService;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;
import vn.elearning.backend_elearing.comon.exception.GlobalExceptionHandler;
import vn.elearning.backend_elearing.course.enums.CategoryType;

import java.time.Instant;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AdminCategoryControllerTest {

    private static final String BASE = "/api/v1/admin/categories";
    private static final Instant AT = Instant.parse("2026-12-09T03:00:00Z");

    private AdminCategoryService service;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        service = mock(AdminCategoryService.class);
        mockMvc = MockMvcBuilders.standaloneSetup(new AdminCategoryController(service))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    private static AdminCategoryResponse category(boolean featured) {
        return new AdminCategoryResponse(1L, "Lập trình Java", "Khóa Java", CategoryType.COURSE, featured,
                2L, 0L, AT, AT);
    }

    @Test
    void list_withoutType() throws Exception {
        when(service.getCategories(null)).thenReturn(List.of(category(false)));

        mockMvc.perform(get(BASE))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Lấy danh sách danh mục thành công"))
                .andExpect(jsonPath("$.data[0].id").value(1))
                .andExpect(jsonPath("$.data[0].title").value("Lập trình Java"))
                .andExpect(jsonPath("$.data[0].categoryType").value("COURSE"))
                .andExpect(jsonPath("$.data[0].featured").value(false))
                .andExpect(jsonPath("$.data[0].coursesCount").value(2))
                .andExpect(jsonPath("$.data[0].articlesCount").value(0))
                .andExpect(jsonPath("$.data[0].updatedAt").exists());
    }

    @Test
    void list_passesType() throws Exception {
        when(service.getCategories(CategoryType.NOTE)).thenReturn(List.of());

        mockMvc.perform(get(BASE).param("type", "NOTE")).andExpect(status().isOk());
        verify(service).getCategories(CategoryType.NOTE);
    }

    @Test
    void list_invalidTypeIs1002() throws Exception {
        mockMvc.perform(get(BASE).param("type", "VIDEO"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(1002));
        verifyNoInteractions(service);
    }

    @Test
    void create_returns201() throws Exception {
        CreateCategoryRequest request = new CreateCategoryRequest("Lập trình Java", null, CategoryType.COURSE, true);
        when(service.create(request)).thenReturn(category(true));

        mockMvc.perform(post(BASE).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Lập trình Java\",\"categoryType\":\"COURSE\",\"featured\":true}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.code").value(201))
                .andExpect(jsonPath("$.message").value("Tạo danh mục thành công"))
                .andExpect(jsonPath("$.data.id").value(1))
                .andExpect(jsonPath("$.data.featured").value(true));
    }

    @Test
    void create_onlyTitleIsEnough() throws Exception {
        CreateCategoryRequest request = new CreateCategoryRequest("Blockchain", null, null, null);
        when(service.create(request)).thenReturn(category(false));

        mockMvc.perform(post(BASE).contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"Blockchain\"}"))
                .andExpect(status().isCreated());
        verify(service).create(request);
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"title\":\"   \"}", "{\"title\":\"X\",\"categoryType\":\"VIDEO\"}"})
    void create_invalidBodyIs400(String body) throws Exception {
        mockMvc.perform(post(BASE).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest());
        verify(service, never()).create(any());
    }

    @Test
    void create_blankTitleReturnsMessage() throws Exception {
        mockMvc.perform(post(BASE).contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(400))
                .andExpect(jsonPath("$.message").value("Tên danh mục không được để trống"));
    }

    @Test
    void update_passesBody() throws Exception {
        UpdateCategoryRequest request = new UpdateCategoryRequest("Lập trình Java", "Khóa Java", true);
        when(service.update(1L, request)).thenReturn(category(true));

        mockMvc.perform(put(BASE + "/1").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Lập trình Java\",\"description\":\"Khóa Java\",\"featured\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Cập nhật danh mục thành công"))
                .andExpect(jsonPath("$.data.featured").value(true));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{\"description\":\"x\",\"featured\":true}",
            "{\"title\":\"  \",\"featured\":true}",
            "{\"title\":\"Java\"}"
    })
    void update_invalidBodyIs400(String body) throws Exception {
        mockMvc.perform(put(BASE + "/1").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(400));
        verify(service, never()).update(any(), any());
    }

    @Test
    void update_tooLongTitleIs400() throws Exception {
        String body = "{\"title\":\"" + "a".repeat(256) + "\",\"featured\":false}";
        mockMvc.perform(put(BASE + "/1").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest());
        verify(service, never()).update(any(), any());
    }

    @Test
    void update_notFoundIs404() throws Exception {
        when(service.update(any(), any())).thenThrow(new AppException(ErrorCode.CATEGORY_NOT_FOUND));

        mockMvc.perform(put(BASE + "/9").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"X\",\"featured\":false}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(2000));
    }

    @Test
    void delete_ok() throws Exception {
        mockMvc.perform(delete(BASE + "/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Xóa danh mục thành công"));
        verify(service).delete(1L);
    }

    @Test
    void delete_inUseIs409() throws Exception {
        doThrow(new AppException(ErrorCode.ADMIN_CATEGORY_IN_USE)).when(service).delete(1L);

        mockMvc.perform(delete(BASE + "/1"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(9003));
    }
}
