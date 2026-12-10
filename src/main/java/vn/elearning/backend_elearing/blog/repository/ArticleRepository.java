package vn.elearning.backend_elearing.blog.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import vn.elearning.backend_elearing.blog.entity.Article;
import vn.elearning.backend_elearing.blog.enums.ArticleStatus;

import java.util.List;
import java.util.Optional;

@Repository
public interface ArticleRepository extends JpaRepository<Article, Long>, JpaSpecificationExecutor<Article> {

    // author, category nạp cùng câu truy vấn; hashtags nạp theo lô (@BatchSize) để tránh N+1
    @Override
    @EntityGraph(attributePaths = {"author", "category"})
    Page<Article> findAll(Specification<Article> spec, Pageable pageable);

    @EntityGraph(attributePaths = {"author", "category", "hashtags"})
    Optional<Article> findWithDetailsById(Long id);

    long countByAuthor_Id(Long authorId);

    long countByCategory_Id(Long categoryId);

    // Đếm số bài viết theo từng danh mục: mỗi phần tử là [categoryId, count]
    @Query("SELECT a.category.id, COUNT(a) FROM Article a GROUP BY a.category.id")
    List<Object[]> countGroupByCategory();

    long countByAuthor_IdAndStatus(Long authorId, ArticleStatus status);

    @Modifying
    @Query("UPDATE Article a SET a.viewCount = a.viewCount + 1 WHERE a.id = :id")
    void incrementViewCount(@Param("id") Long id);
}
