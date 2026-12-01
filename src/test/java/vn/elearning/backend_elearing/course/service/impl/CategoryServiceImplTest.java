package vn.elearning.backend_elearing.course.service.impl;

import org.junit.jupiter.api.Test;
import vn.elearning.backend_elearing.course.dto.response.CategoryResponse;
import vn.elearning.backend_elearing.course.entity.Category;
import vn.elearning.backend_elearing.course.enums.CategoryType;
import vn.elearning.backend_elearing.course.repository.CategoryRepository;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

class CategoryServiceImplTest {

    private final CategoryRepository categoryRepository = mock(CategoryRepository.class);
    private final CategoryServiceImpl categoryService = new CategoryServiceImpl(categoryRepository);

    @Test
    void mapsAllCategoriesSortedByTitle() {
        when(categoryRepository.findAllByOrderByTitleAsc()).thenReturn(List.of(
                Category.builder().id(6L).title("BACKEND").build(),
                Category.builder().id(12L).title("DEVOPS").categoryType(CategoryType.NOTE).build()));

        List<CategoryResponse> result = categoryService.getAllCategories();

        assertThat(result).containsExactly(
                new CategoryResponse(6L, "BACKEND", CategoryType.COURSE),
                new CategoryResponse(12L, "DEVOPS", CategoryType.NOTE));
        verify(categoryRepository).findAllByOrderByTitleAsc();
    }
}
