package vn.elearning.backend_elearing.course.controller;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import vn.elearning.backend_elearing.comon.exception.GlobalExceptionHandler;
import vn.elearning.backend_elearing.course.dto.response.CategoryResponse;
import vn.elearning.backend_elearing.course.enums.CategoryType;
import vn.elearning.backend_elearing.course.service.CategoryService;

import java.util.List;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class CategoryControllerTest {

    private CategoryService categoryService;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        categoryService = mock(CategoryService.class);
        mockMvc = MockMvcBuilders.standaloneSetup(new CategoryController(categoryService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void returnsAllCategories() throws Exception {
        when(categoryService.getAllCategories()).thenReturn(List.of(
                CategoryResponse.builder().id(6L).title("BACKEND").categoryType(CategoryType.COURSE).build(),
                CategoryResponse.builder().id(12L).title("DEVOPS").categoryType(CategoryType.COURSE).build()));

        mockMvc.perform(get("/api/v1/categories"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.length()").value(2))
                .andExpect(jsonPath("$.data[0].id").value(6))
                .andExpect(jsonPath("$.data[0].title").value("BACKEND"))
                .andExpect(jsonPath("$.data[1].title").value("DEVOPS"));

        verify(categoryService).getAllCategories();
    }

    @Test
    void returnsEmptyListWhenNoCategory() throws Exception {
        when(categoryService.getAllCategories()).thenReturn(List.of());

        mockMvc.perform(get("/api/v1/categories"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(0));
    }
}
