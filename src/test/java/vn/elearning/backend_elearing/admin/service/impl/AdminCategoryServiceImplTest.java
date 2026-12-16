package vn.elearning.backend_elearing.admin.service.impl;

import vn.elearning.backend_elearing.audit.enums.AuditAction;
import vn.elearning.backend_elearing.audit.enums.AuditTargetType;
import vn.elearning.backend_elearing.audit.service.AuditLogService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import vn.elearning.backend_elearing.admin.dto.request.CreateCategoryRequest;
import vn.elearning.backend_elearing.admin.dto.request.UpdateCategoryRequest;
import vn.elearning.backend_elearing.admin.dto.response.AdminCategoryResponse;
import vn.elearning.backend_elearing.blog.repository.ArticleRepository;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;
import vn.elearning.backend_elearing.course.entity.Category;
import vn.elearning.backend_elearing.course.enums.CategoryType;
import vn.elearning.backend_elearing.course.repository.CategoryRepository;
import vn.elearning.backend_elearing.course.repository.CourseRepository;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.*;

class AdminCategoryServiceImplTest {

    private CategoryRepository categoryRepository;
    private CourseRepository courseRepository;
    private ArticleRepository articleRepository;
    private AdminCategoryServiceImpl service;

    private AuditLogService auditLogService;

    @BeforeEach
    void setUp() {
        categoryRepository = mock(CategoryRepository.class);
        courseRepository = mock(CourseRepository.class);
        articleRepository = mock(ArticleRepository.class);
        auditLogService = mock(AuditLogService.class);
        service = new AdminCategoryServiceImpl(categoryRepository, courseRepository, articleRepository, auditLogService);
        when(categoryRepository.saveAndFlush(any(Category.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    private static Category category(long id, String title, CategoryType type) {
        return Category.builder().id(id).title(title).description("Mô tả cũ").categoryType(type).build();
    }

    private Category existing(long id) {
        Category category = category(id, "Java", CategoryType.COURSE);
        when(categoryRepository.findById(id)).thenReturn(Optional.of(category));
        return category;
    }

    // ---------- getCategories ----------

    @Test
    void list_allTypesWithCounts() {
        when(categoryRepository.findAllByOrderByTitleAsc()).thenReturn(List.of(
                category(2L, "CSDL", CategoryType.COURSE), category(3L, "Ghi chú", CategoryType.NOTE)));
        when(courseRepository.countGroupByCategory()).thenReturn(List.<Object[]>of(new Object[]{2L, 5L}));
        when(articleRepository.countGroupByCategory()).thenReturn(List.<Object[]>of(new Object[]{3L, 2L}));

        List<AdminCategoryResponse> result = service.getCategories(null);

        assertThat(result).extracting(AdminCategoryResponse::id).containsExactly(2L, 3L);
        assertThat(result.get(0).coursesCount()).isEqualTo(5L);
        assertThat(result.get(0).articlesCount()).isZero();
        assertThat(result.get(1).coursesCount()).isZero();
        assertThat(result.get(1).articlesCount()).isEqualTo(2L);
        assertThat(result.get(1).categoryType()).isEqualTo(CategoryType.NOTE);
        verify(categoryRepository, never()).findByCategoryTypeOrderByTitleAsc(any());
    }

    @Test
    void list_filtersByType() {
        when(categoryRepository.findByCategoryTypeOrderByTitleAsc(CategoryType.COURSE))
                .thenReturn(List.of(category(1L, "Java", CategoryType.COURSE)));
        when(courseRepository.countGroupByCategory()).thenReturn(List.of());
        when(articleRepository.countGroupByCategory()).thenReturn(List.of());

        List<AdminCategoryResponse> result = service.getCategories(CategoryType.COURSE);

        assertThat(result).singleElement().satisfies(c -> {
            assertThat(c.title()).isEqualTo("Java");
            assertThat(c.coursesCount()).isZero();
            assertThat(c.featured()).isFalse();
        });
        verify(categoryRepository, never()).findAllByOrderByTitleAsc();
    }

    // ---------- create ----------

    @Test
    void create_usesGivenValues() {
        AdminCategoryResponse result = service.create(
                new CreateCategoryRequest("  Ghi chú Java  ", "  Mẹo hay  ", CategoryType.NOTE, true));

        ArgumentCaptor<Category> saved = ArgumentCaptor.forClass(Category.class);
        verify(categoryRepository).saveAndFlush(saved.capture());
        assertThat(saved.getValue().getId()).isNull();
        assertThat(saved.getValue().getTitle()).isEqualTo("Ghi chú Java");
        assertThat(saved.getValue().getDescription()).isEqualTo("Mẹo hay");
        assertThat(saved.getValue().getCategoryType()).isEqualTo(CategoryType.NOTE);
        assertThat(saved.getValue().isFeatured()).isTrue();
        assertThat(result.title()).isEqualTo("Ghi chú Java");
        assertThat(result.coursesCount()).isZero();
        assertThat(result.articlesCount()).isZero();
        verifyNoInteractions(courseRepository, articleRepository);
    }

    @Test
    void create_appliesDefaults() {
        service.create(new CreateCategoryRequest("Blockchain", "   ", null, null));

        ArgumentCaptor<Category> saved = ArgumentCaptor.forClass(Category.class);
        verify(categoryRepository).saveAndFlush(saved.capture());
        assertThat(saved.getValue().getCategoryType()).isEqualTo(CategoryType.COURSE);
        assertThat(saved.getValue().isFeatured()).isFalse();
        assertThat(saved.getValue().getDescription()).isNull();
    }

    // ---------- update ----------

    @Test
    void update_overwritesFieldsAndReturnsCounts() {
        Category category = existing(1L);
        when(courseRepository.countByCategory_Id(1L)).thenReturn(3L);
        when(articleRepository.countByCategory_Id(1L)).thenReturn(1L);

        AdminCategoryResponse result = service.update(1L,
                new UpdateCategoryRequest("  Lập trình Java  ", "  Khóa Java  ", true));

        assertThat(category.getTitle()).isEqualTo("Lập trình Java");
        assertThat(category.getDescription()).isEqualTo("Khóa Java");
        assertThat(category.isFeatured()).isTrue();
        verify(categoryRepository).saveAndFlush(category);
        assertThat(result.title()).isEqualTo("Lập trình Java");
        assertThat(result.featured()).isTrue();
        assertThat(result.coursesCount()).isEqualTo(3L);
        assertThat(result.articlesCount()).isEqualTo(1L);
    }

    @ParameterizedTest
    @CsvSource(value = {"NULL", "'   '"}, nullValues = "NULL")
    void update_blankDescriptionClearsIt(String description) {
        Category category = existing(1L);

        service.update(1L, new UpdateCategoryRequest("Java", description, false));

        assertThat(category.getDescription()).isNull();
        assertThat(category.isFeatured()).isFalse();
    }

    @Test
    void update_notFound() {
        when(categoryRepository.findById(9L)).thenReturn(Optional.empty());

        assertErrorCode(() -> service.update(9L, new UpdateCategoryRequest("X", null, false)),
                ErrorCode.CATEGORY_NOT_FOUND);
        verify(categoryRepository, never()).saveAndFlush(any());
    }

    // ---------- delete ----------

    @Test
    void delete_removesProfileLinksThenCategory() {
        Category category = existing(1L);
        when(courseRepository.countByCategory_Id(1L)).thenReturn(0L);
        when(articleRepository.countByCategory_Id(1L)).thenReturn(0L);

        service.delete(1L);

        InOrder order = inOrder(categoryRepository);
        order.verify(categoryRepository).deleteProfileLinks(1L);
        order.verify(categoryRepository).delete(category);
        verify(auditLogService).record(AuditAction.CATEGORY_DELETED, AuditTargetType.CATEGORY, 1L, category.getTitle());
    }

    @ParameterizedTest
    @CsvSource({"1, 0", "0, 2", "4, 1"})
    void delete_blockedWhenInUse(long courses, long articles) {
        existing(1L);
        when(courseRepository.countByCategory_Id(1L)).thenReturn(courses);
        when(articleRepository.countByCategory_Id(1L)).thenReturn(articles);

        assertErrorCode(() -> service.delete(1L), ErrorCode.ADMIN_CATEGORY_IN_USE);
        verify(categoryRepository, never()).deleteProfileLinks(anyLong());
        verify(categoryRepository, never()).delete(any(Category.class));
    }

    @Test
    void delete_notFound() {
        when(categoryRepository.findById(9L)).thenReturn(Optional.empty());

        assertErrorCode(() -> service.delete(9L), ErrorCode.CATEGORY_NOT_FOUND);
        verify(categoryRepository, never()).delete(any(Category.class));
    }

    private static void assertErrorCode(Runnable call, ErrorCode expected) {
        assertThatThrownBy(call::run)
                .isInstanceOf(AppException.class)
                .extracting(e -> ((AppException) e).getErrorCode())
                .isEqualTo(expected);
    }
}
