package vn.elearning.backend_elearing.blog.service.impl;

import vn.elearning.backend_elearing.audit.enums.AuditAction;
import vn.elearning.backend_elearing.audit.enums.AuditTargetType;
import vn.elearning.backend_elearing.audit.service.AuditLogService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import vn.elearning.backend_elearing.blog.dto.request.CreateArticleRequest;
import vn.elearning.backend_elearing.blog.dto.request.UpdateArticleFeaturedRequest;
import vn.elearning.backend_elearing.blog.dto.request.UpdateArticleStatusRequest;
import vn.elearning.backend_elearing.blog.dto.response.ArticleResponse;
import vn.elearning.backend_elearing.blog.entity.Article;
import vn.elearning.backend_elearing.blog.enums.ArticleStatus;
import vn.elearning.backend_elearing.blog.enums.ArticleType;
import vn.elearning.backend_elearing.blog.repository.ArticleRepository;
import vn.elearning.backend_elearing.community.entity.Hashtag;
import vn.elearning.backend_elearing.community.repository.HashtagRepository;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;
import vn.elearning.backend_elearing.course.entity.Category;
import vn.elearning.backend_elearing.course.enums.CategoryType;
import vn.elearning.backend_elearing.course.repository.CategoryRepository;
import vn.elearning.backend_elearing.user.entity.User;
import vn.elearning.backend_elearing.user.enums.UserRole;
import vn.elearning.backend_elearing.user.repository.UserRepository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ArticleServiceImplTest {
    @Mock
    private ArticleRepository articleRepository;
    @Mock
    private CategoryRepository categoryRepository;
    @Mock
    private HashtagRepository hashtagRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private AuditLogService auditLogService;
    @InjectMocks
    private ArticleServiceImpl service;

    private User teacher;
    private Category category;
    private Article article;

    @BeforeEach
    void setUp() {
        teacher = User.builder().id(5L).fullName("Giảng viên A").role(UserRole.TEACHER).build();
        category = Category.builder().id(12L).title("Kafka").categoryType(CategoryType.ARTICLE).build();
        article = Article.builder()
                .id(100L).title("Kafka là gì?").content("Nội dung").articleType(ArticleType.GUIDE)
                .author(teacher).category(category)
                .build();
    }

    @Test
    void createsPublishedArticleWithNormalizedTags() {
        when(userRepository.findById(5L)).thenReturn(Optional.of(teacher));
        when(categoryRepository.findByIdAndCategoryType(12L, CategoryType.ARTICLE)).thenReturn(Optional.of(category));
        when(hashtagRepository.findAllByNameIn(List.of("kafka", "streaming")))
                .thenReturn(List.of(Hashtag.builder().id(1L).name("kafka").build()));
        when(hashtagRepository.saveAll(anyList())).thenAnswer(invocation -> invocation.getArgument(0));

        CreateArticleRequest request = CreateArticleRequest.builder()
                .title("  Kafka là gì?  ").content("Nội dung").articleType(ArticleType.GUIDE).categoryId(12L)
                .tags(List.of("#Kafka", "streaming", "kafka", "  "))
                .publish(true)
                .build();

        ArticleResponse response = service.createArticle(request, 5L);

        assertEquals("Kafka là gì?", response.title());
        assertEquals(ArticleStatus.PUBLISHED, response.status());
        assertNotNull(response.publishedAt());
        assertEquals(List.of("kafka", "streaming"), response.tags());
        assertEquals("Kafka", response.categoryTitle());
        assertEquals("Giảng viên A", response.authorName());
        verify(articleRepository).save(any(Article.class));
    }

    @Test
    void createsDraftByDefault() {
        when(userRepository.findById(5L)).thenReturn(Optional.of(teacher));
        when(categoryRepository.findByIdAndCategoryType(12L, CategoryType.ARTICLE)).thenReturn(Optional.of(category));

        ArticleResponse response = service.createArticle(CreateArticleRequest.builder()
                .title("Bài nháp").content("Nội dung").articleType(ArticleType.QUESTION).categoryId(12L)
                .build(), 5L);

        assertEquals(ArticleStatus.DRAFT, response.status());
        assertNull(response.publishedAt());
        assertEquals(List.of(), response.tags());
    }

    @Test
    void rejectsStudentWriter() {
        when(userRepository.findById(7L))
                .thenReturn(Optional.of(User.builder().id(7L).role(UserRole.STUDENT).build()));

        AppException exception = assertThrows(AppException.class, () -> service.createArticle(
                CreateArticleRequest.builder().title("x").content("y").articleType(ArticleType.GUIDE).categoryId(12L)
                        .build(), 7L));

        assertEquals(ErrorCode.FORBIDDEN, exception.getErrorCode());
        verifyNoInteractions(articleRepository);
    }

    @Test
    void rejectsCategoryThatIsNotArticleType() {
        when(userRepository.findById(5L)).thenReturn(Optional.of(teacher));
        when(categoryRepository.findByIdAndCategoryType(12L, CategoryType.ARTICLE)).thenReturn(Optional.empty());

        AppException exception = assertThrows(AppException.class, () -> service.createArticle(
                CreateArticleRequest.builder().title("x").content("y").articleType(ArticleType.GUIDE).categoryId(12L)
                        .build(), 5L));

        assertEquals(ErrorCode.CATEGORY_NOT_FOUND, exception.getErrorCode());
    }

    @ParameterizedTest
    @CsvSource({"DRAFT, PUBLISHED", "PUBLISHED, ARCHIVED", "ARCHIVED, PUBLISHED", "PUBLISHED, DRAFT", "ARCHIVED, DRAFT"})
    void updatesStatusForAllowedTransitions(ArticleStatus from, ArticleStatus to) {
        article.setStatus(from);
        when(userRepository.findById(5L)).thenReturn(Optional.of(teacher));
        when(articleRepository.findWithDetailsById(100L)).thenReturn(Optional.of(article));

        ArticleResponse response = service.updateStatus(100L, new UpdateArticleStatusRequest(to), 5L);

        assertEquals(to, response.status());
    }

    @ParameterizedTest
    @CsvSource({"DRAFT, DRAFT", "DRAFT, ARCHIVED", "PUBLISHED, PUBLISHED"})
    void rejectsInvalidStatusTransitions(ArticleStatus from, ArticleStatus to) {
        article.setStatus(from);
        when(userRepository.findById(5L)).thenReturn(Optional.of(teacher));
        when(articleRepository.findWithDetailsById(100L)).thenReturn(Optional.of(article));

        AppException exception = assertThrows(AppException.class,
                () -> service.updateStatus(100L, new UpdateArticleStatusRequest(to), 5L));

        assertEquals(ErrorCode.ARTICLE_INVALID_STATUS_TRANSITION, exception.getErrorCode());
    }

    @Test
    void keepsFirstPublishedAtWhenRepublishing() {
        Instant firstPublish = Instant.parse("2026-11-02T08:00:00Z");
        article.setStatus(ArticleStatus.ARCHIVED);
        article.setPublishedAt(firstPublish);
        when(userRepository.findById(5L)).thenReturn(Optional.of(teacher));
        when(articleRepository.findWithDetailsById(100L)).thenReturn(Optional.of(article));

        ArticleResponse response = service.updateStatus(100L,
                new UpdateArticleStatusRequest(ArticleStatus.PUBLISHED), 5L);

        assertEquals(firstPublish, response.publishedAt());
    }

    @Test
    void hidesArticleOfAnotherTeacher() {
        User other = User.builder().id(6L).role(UserRole.TEACHER).build();
        when(userRepository.findById(6L)).thenReturn(Optional.of(other));
        when(articleRepository.findWithDetailsById(100L)).thenReturn(Optional.of(article));

        AppException exception = assertThrows(AppException.class, () -> service.deleteArticle(100L, 6L));

        assertEquals(ErrorCode.ARTICLE_NOT_FOUND, exception.getErrorCode());
        verify(articleRepository, never()).delete(any(Article.class));
    }

    @Test
    void adminCanDeleteAnyArticle() {
        when(userRepository.findById(1L))
                .thenReturn(Optional.of(User.builder().id(1L).role(UserRole.ADMIN).build()));
        when(articleRepository.findWithDetailsById(100L)).thenReturn(Optional.of(article));

        service.deleteArticle(100L, 1L);

        verify(articleRepository).delete(article);
        verify(auditLogService).record(org.mockito.ArgumentMatchers.argThat(u -> u.getId() == 1L),
                org.mockito.ArgumentMatchers.eq(AuditAction.ARTICLE_DELETED_BY_ADMIN),
                org.mockito.ArgumentMatchers.eq(AuditTargetType.ARTICLE), org.mockito.ArgumentMatchers.eq(100L),
                org.mockito.ArgumentMatchers.anyString());
    }

    @Test
    void onlyAdminSetsFeaturedOrder() {
        when(userRepository.findById(5L)).thenReturn(Optional.of(teacher));

        AppException exception = assertThrows(AppException.class,
                () -> service.updateFeatured(100L, new UpdateArticleFeaturedRequest(1), 5L));

        assertEquals(ErrorCode.FORBIDDEN, exception.getErrorCode());
    }

    @Test
    void incrementsViewCountWhenOtherUserReadsPublishedArticle() {
        article.setStatus(ArticleStatus.PUBLISHED);
        article.setViewCount(10L);
        when(articleRepository.findWithDetailsById(100L)).thenReturn(Optional.of(article));
        when(userRepository.findById(9L))
                .thenReturn(Optional.of(User.builder().id(9L).role(UserRole.STUDENT).build()));

        ArticleResponse response = service.getArticle(100L, 9L);

        assertEquals(11L, response.viewCount());
        verify(articleRepository).incrementViewCount(100L);
    }

    @Test
    void authorViewDoesNotIncrementViewCount() {
        article.setStatus(ArticleStatus.PUBLISHED);
        when(articleRepository.findWithDetailsById(100L)).thenReturn(Optional.of(article));
        when(userRepository.findById(5L)).thenReturn(Optional.of(teacher));

        service.getArticle(100L, 5L);

        verify(articleRepository, never()).incrementViewCount(any());
    }

    @Test
    void hidesDraftFromOtherUsers() {
        when(articleRepository.findWithDetailsById(100L)).thenReturn(Optional.of(article));
        when(userRepository.findById(9L))
                .thenReturn(Optional.of(User.builder().id(9L).role(UserRole.STUDENT).build()));

        AppException exception = assertThrows(AppException.class, () -> service.getArticle(100L, 9L));

        assertEquals(ErrorCode.ARTICLE_NOT_FOUND, exception.getErrorCode());
    }

    @Test
    void countsMyArticlesByStatus() {
        when(userRepository.findById(5L)).thenReturn(Optional.of(teacher));
        when(articleRepository.countByAuthor_Id(5L)).thenReturn(6L);
        when(articleRepository.countByAuthor_IdAndStatus(5L, ArticleStatus.PUBLISHED)).thenReturn(4L);
        when(articleRepository.countByAuthor_IdAndStatus(5L, ArticleStatus.DRAFT)).thenReturn(1L);
        when(articleRepository.countByAuthor_IdAndStatus(5L, ArticleStatus.ARCHIVED)).thenReturn(1L);

        var stats = service.getMyStats(5L);

        assertEquals(6L, stats.total());
        assertEquals(4L, stats.published());
        assertEquals(1L, stats.draft());
        assertEquals(1L, stats.archived());
    }
}
