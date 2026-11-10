package vn.elearning.backend_elearing.course.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import vn.elearning.backend_elearing.course.entity.Category;

@Repository
public interface CategoryRepository extends JpaRepository<Category, Long> {
}
