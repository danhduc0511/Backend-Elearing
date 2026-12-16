package vn.elearning.backend_elearing.blog.service.impl;

import vn.elearning.backend_elearing.audit.enums.AuditAction;
import vn.elearning.backend_elearing.audit.enums.AuditTargetType;
import vn.elearning.backend_elearing.audit.service.AuditLogService;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.elearning.backend_elearing.blog.dto.request.CreateArticleRequest;
import vn.elearning.backend_elearing.blog.dto.request.UpdateArticleFeaturedRequest;
import vn.elearning.backend_elearing.blog.dto.request.UpdateArticleRequest;
import vn.elearning.backend_elearing.blog.dto.request.UpdateArticleStatusRequest;
import vn.elearning.backend_elearing.blog.dto.response.ArticleResponse;
import vn.elearning.backend_elearing.blog.dto.response.ArticleStatsResponse;
import vn.elearning.backend_elearing.blog.entity.Article;
import vn.elearning.backend_elearing.blog.enums.ArticleStatus;
import vn.elearning.backend_elearing.blog.enums.ArticleType;
import vn.elearning.backend_elearing.blog.repository.ArticleRepository;
import vn.elearning.backend_elearing.blog.service.ArticleService;
import vn.elearning.backend_elearing.community.entity.Hashtag;
import vn.elearning.backend_elearing.community.repository.HashtagRepository;
import vn.elearning.backend_elearing.comon.dto.PageResponse;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;
import vn.elearning.backend_elearing.course.entity.Category;
import vn.elearning.backend_elearing.course.enums.CategoryType;
import vn.elearning.backend_elearing.course.repository.CategoryRepository;
import vn.elearning.backend_elearing.user.entity.User;
import vn.elearning.backend_elearing.user.enums.UserRole;
import vn.elearning.backend_elearing.user.repository.UserRepository;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ArticleServiceImpl implements ArticleService {

    private final ArticleRepository articleRepository;
    private final CategoryRepository categoryRepository;
    private final HashtagRepository hashtagRepository;
    private final UserRepository userRepository;
    private final AuditLogService auditLogService;

    @Override
    @Transactional
    public ArticleResponse createArticle(CreateArticleRequest request, Long userId) {
        // 1. Chỉ giảng viên hoặc admin được viết bài
        User author = getWriter(userId);

        // 2. Dựng bài viết, mặc định DRAFT; publish = true thì xuất bản luôn
        Article article = Article.builder()
                .title(request.title().trim())
                .summary(trimToNull(request.summary()))
                .content(request.content())
                .thumbnailUrl(trimToNull(request.thumbnailUrl()))
                .articleType(request.articleType())
                .isPremium(Boolean.TRUE.equals(request.premium()))
                .category(getArticleCategory(request.categoryId()))
                .author(author)
                .hashtags(resolveTags(request.tags()))
                .build();
        if (Boolean.TRUE.equals(request.publish())) {
            publish(article);
        }

        // 3. Lưu và trả kết quả
        articleRepository.save(article);
        return toArticleResponse(article);
    }

    @Override
    @Transactional
    public ArticleResponse updateArticle(Long articleId, UpdateArticleRequest request, Long userId) {
        // 1. Lấy bài mà người gọi được quyền sửa
        Article article = getManagedArticle(articleId, getWriter(userId));

        // 2. Ghi đè các trường client được phép sửa
        article.setTitle(request.title().trim());
        article.setSummary(trimToNull(request.summary()));
        article.setContent(request.content());
        article.setThumbnailUrl(trimToNull(request.thumbnailUrl()));
        article.setArticleType(request.articleType());
        article.setIsPremium(Boolean.TRUE.equals(request.premium()));
        article.setCategory(getArticleCategory(request.categoryId()));
        article.getHashtags().clear();
        article.getHashtags().addAll(resolveTags(request.tags()));

        // 3. Lưu và trả kết quả
        articleRepository.save(article);
        return toArticleResponse(article);
    }

    @Override
    @Transactional
    public void deleteArticle(Long articleId, Long userId) {
        // 1. Lấy bài mà người gọi được quyền xoá
        User writer = getWriter(userId);
        Article article = getManagedArticle(articleId, writer);
        // Admin xoá bài của người khác thì ghi nhật ký (lấy thông tin trước khi xoá)
        boolean byAdmin = writer.getRole() == UserRole.ADMIN && !article.getAuthor().getId().equals(writer.getId());
        String detail = byAdmin ? article.getTitle() + " (tác giả: " + article.getAuthor().getEmail() + ")" : null;
        // 2. Xoá cứng, bảng article_hashtags tự xoá theo ON DELETE CASCADE
        articleRepository.delete(article);
        if (byAdmin) {
            auditLogService.record(writer, AuditAction.ARTICLE_DELETED_BY_ADMIN, AuditTargetType.ARTICLE, articleId, detail);
        }
    }

    @Override
    @Transactional
    public ArticleResponse updateStatus(Long articleId, UpdateArticleStatusRequest request, Long userId) {
        // 1. Lấy bài mà người gọi được quyền đổi trạng thái
        Article article = getManagedArticle(articleId, getWriter(userId));

        // 2. Kiểm tra luật chuyển trạng thái: không chuyển sang chính nó, không DRAFT -> ARCHIVED
        ArticleStatus from = article.getStatus();
        ArticleStatus to = request.status();
        if (from == to || (from == ArticleStatus.DRAFT && to == ArticleStatus.ARCHIVED)) {
            throw new AppException(ErrorCode.ARTICLE_INVALID_STATUS_TRANSITION);
        }

        // 3. Cập nhật trạng thái; publishedAt chỉ đặt ở lần xuất bản đầu tiên
        if (to == ArticleStatus.PUBLISHED) {
            publish(article);
        } else {
            article.setStatus(to);
        }
        articleRepository.save(article);
        return toArticleResponse(article);
    }

    @Override
    @Transactional
    public ArticleResponse updateFeatured(Long articleId, UpdateArticleFeaturedRequest request, Long userId) {
        // 1. Chỉ admin được đặt bài nổi bật
        User user = getUser(userId);
        if (user.getRole() != UserRole.ADMIN) {
            throw new AppException(ErrorCode.FORBIDDEN);
        }

        // 2. Cập nhật thứ tự nổi bật (null = bỏ nổi bật)
        Article article = articleRepository.findWithDetailsById(articleId)
                .orElseThrow(() -> new AppException(ErrorCode.ARTICLE_NOT_FOUND));
        article.setFeaturedOrder(request.featuredOrder());
        articleRepository.save(article);
        return toArticleResponse(article);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<ArticleResponse> getMyArticles(Long userId, ArticleStatus status, String keyword,
                                                       int page, int size) {
        // 1. Chỉ giảng viên hoặc admin có danh sách bài của mình
        getWriter(userId);

        // 2. Lọc theo tác giả, trạng thái, từ khoá; bài mới tạo đứng trước
        Specification<Article> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.equal(root.get("author").get("id"), userId));
            if (status != null) {
                predicates.add(cb.equal(root.get("status"), status));
            }
            addKeyword(predicates, root, cb, keyword);
            return cb.and(predicates.toArray(Predicate[]::new));
        };
        Sort sort = Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id"));

        // 3. Truy vấn và map sang response
        return toPageResponse(articleRepository.findAll(spec, pageable(page, size, sort)));
    }

    @Override
    @Transactional(readOnly = true)
    public ArticleStatsResponse getMyStats(Long userId) {
        // 1. Chỉ giảng viên hoặc admin có thống kê bài viết
        getWriter(userId);

        // 2. Đếm tổng và theo từng trạng thái
        return ArticleStatsResponse.builder()
                .total(articleRepository.countByAuthor_Id(userId))
                .published(articleRepository.countByAuthor_IdAndStatus(userId, ArticleStatus.PUBLISHED))
                .draft(articleRepository.countByAuthor_IdAndStatus(userId, ArticleStatus.DRAFT))
                .archived(articleRepository.countByAuthor_IdAndStatus(userId, ArticleStatus.ARCHIVED))
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<ArticleResponse> getPublishedArticles(String keyword, Long categoryId, ArticleType type,
                                                              String tag, int page, int size) {
        // 1. Chỉ lấy bài đã xuất bản, áp các bộ lọc có giá trị
        String tagName = normalizeTag(tag);
        Specification<Article> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.equal(root.get("status"), ArticleStatus.PUBLISHED));
            addKeyword(predicates, root, cb, keyword);
            if (categoryId != null) {
                predicates.add(cb.equal(root.get("category").get("id"), categoryId));
            }
            if (type != null) {
                predicates.add(cb.equal(root.get("articleType"), type));
            }
            if (tagName != null) {
                predicates.add(cb.equal(root.join("hashtags").get("name"), tagName));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };

        // 2. Bài nổi bật đứng trước (PostgreSQL xếp NULL cuối khi ASC), rồi bài mới xuất bản
        Sort sort = Sort.by(Sort.Order.asc("featuredOrder"), Sort.Order.desc("publishedAt"), Sort.Order.desc("id"));

        // 3. Truy vấn và map sang response
        return toPageResponse(articleRepository.findAll(spec, pageable(page, size, sort)));
    }

    @Override
    @Transactional
    public ArticleResponse getArticle(Long articleId, Long userId) {
        // 1. Lấy bài và người xem
        Article article = articleRepository.findWithDetailsById(articleId)
                .orElseThrow(() -> new AppException(ErrorCode.ARTICLE_NOT_FOUND));
        User viewer = getUser(userId);
        boolean isAuthor = article.getAuthor().getId().equals(userId);

        // 2. Bài chưa xuất bản chỉ tác giả hoặc admin xem được
        if (article.getStatus() != ArticleStatus.PUBLISHED && !isAuthor && viewer.getRole() != UserRole.ADMIN) {
            throw new AppException(ErrorCode.ARTICLE_NOT_FOUND);
        }

        // 3. Người khác tác giả xem bài đã xuất bản thì tăng lượt xem (cộng trong DB để không mất lượt)
        ArticleResponse response = toArticleResponse(article);
        if (!isAuthor && article.getStatus() == ArticleStatus.PUBLISHED) {
            articleRepository.incrementViewCount(articleId);
            response = response.toBuilder().viewCount(response.viewCount() + 1).build();
        }
        return response;
    }

    private User getUser(Long userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new AppException(ErrorCode.USER_NOT_FOUND));
    }

    private User getWriter(Long userId) {
        User user = getUser(userId);
        if (user.getRole() != UserRole.TEACHER && user.getRole() != UserRole.ADMIN) {
            throw new AppException(ErrorCode.FORBIDDEN);
        }
        return user;
    }

    // Bài của người khác (trừ admin) trả 404 để không lộ sự tồn tại của bài
    private Article getManagedArticle(Long articleId, User user) {
        Article article = articleRepository.findWithDetailsById(articleId)
                .orElseThrow(() -> new AppException(ErrorCode.ARTICLE_NOT_FOUND));
        if (user.getRole() != UserRole.ADMIN && !article.getAuthor().getId().equals(user.getId())) {
            throw new AppException(ErrorCode.ARTICLE_NOT_FOUND);
        }
        return article;
    }

    private Category getArticleCategory(Long categoryId) {
        return categoryRepository.findByIdAndCategoryType(categoryId, CategoryType.ARTICLE)
                .orElseThrow(() -> new AppException(ErrorCode.CATEGORY_NOT_FOUND));
    }

    private void publish(Article article) {
        article.setStatus(ArticleStatus.PUBLISHED);
        if (article.getPublishedAt() == null) {
            article.setPublishedAt(Instant.now());
        }
    }

    // Chuẩn hoá tên tag, dùng lại tag đã có và tạo tag mới nếu chưa có
    private Set<Hashtag> resolveTags(List<String> tags) {
        if (tags == null || tags.isEmpty()) {
            return new LinkedHashSet<>();
        }
        List<String> names = tags.stream()
                .map(this::normalizeTag)
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        if (names.isEmpty()) {
            return new LinkedHashSet<>();
        }

        Map<String, Hashtag> existing = hashtagRepository.findAllByNameIn(names).stream()
                .collect(Collectors.toMap(Hashtag::getName, Function.identity()));
        List<Hashtag> created = hashtagRepository.saveAll(names.stream()
                .filter(name -> !existing.containsKey(name))
                .map(name -> Hashtag.builder().name(name).build())
                .toList());
        created.forEach(hashtag -> existing.put(hashtag.getName(), hashtag));

        Set<Hashtag> result = new LinkedHashSet<>();
        names.forEach(name -> result.add(existing.get(name)));
        return result;
    }

    private String normalizeTag(String tag) {
        if (tag == null) {
            return null;
        }
        String name = tag.trim().replaceFirst("^#+", "").trim().toLowerCase(Locale.ROOT);
        return name.isEmpty() ? null : name;
    }

    private void addKeyword(List<Predicate> predicates, Root<Article> root,
                            CriteriaBuilder cb, String keyword) {
        if (keyword != null && !keyword.isBlank()) {
            String pattern = "%" + keyword.trim().toLowerCase(Locale.ROOT) + "%";
            predicates.add(cb.like(cb.lower(root.get("title")), pattern));
        }
    }

    private Pageable pageable(int page, int size, Sort sort) {
        if (page < 1 || size <= 0) {
            throw new AppException(ErrorCode.INVALID_REQUEST);
        }
        return PageRequest.of(page - 1, size, sort);
    }

    private PageResponse<ArticleResponse> toPageResponse(Page<Article> articles) {
        return PageResponse.<ArticleResponse>builder()
                .content(articles.getContent().stream().map(this::toArticleResponse).toList())
                .page(articles.getNumber() + 1)
                .size(articles.getSize())
                .totalElements(articles.getTotalElements())
                .totalPages(articles.getTotalPages())
                .build();
    }

    private String trimToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private ArticleResponse toArticleResponse(Article article) {
        return ArticleResponse.builder()
                .id(article.getId())
                .title(article.getTitle())
                .summary(article.getSummary())
                .content(article.getContent())
                .thumbnailUrl(article.getThumbnailUrl())
                .articleType(article.getArticleType())
                .status(article.getStatus())
                .premium(Boolean.TRUE.equals(article.getIsPremium()))
                .featuredOrder(article.getFeaturedOrder())
                .viewCount(article.getViewCount() == null ? 0 : article.getViewCount())
                .publishedAt(article.getPublishedAt())
                .categoryId(article.getCategory().getId())
                .categoryTitle(article.getCategory().getTitle())
                .tags(article.getHashtags().stream()
                        .map(Hashtag::getName)
                        .sorted(Comparator.naturalOrder())
                        .toList())
                .authorId(article.getAuthor().getId())
                .authorName(article.getAuthor().getFullName())
                .createdAt(article.getCreatedAt())
                .updatedAt(article.getUpdatedAt())
                .build();
    }
}
