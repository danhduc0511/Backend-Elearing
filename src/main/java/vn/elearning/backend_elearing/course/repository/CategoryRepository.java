package vn.elearning.backend_elearing.course.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import vn.elearning.backend_elearing.course.entity.Category;
import vn.elearning.backend_elearing.course.enums.CategoryType;

import java.util.List;
import java.util.Optional;

@Repository
public interface CategoryRepository extends JpaRepository<Category, Long> {
    List<Category> findAllByOrderByTitleAsc();

    Optional<Category> findByIdAndCategoryType(Long id, CategoryType categoryType);

    List<Category> findByCategoryTypeOrderByTitleAsc(CategoryType categoryType);

    // Gỡ danh mục khỏi sở thích học tập của mọi học viên (trước khi xóa danh mục)
    @Modifying
    @Query(value = "DELETE FROM learning_profile_categories WHERE category_id = :categoryId", nativeQuery = true)
    int deleteProfileLinks(@Param("categoryId") Long categoryId);
}
