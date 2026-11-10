package vn.elearning.backend_elearing.course.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import vn.elearning.backend_elearing.course.entity.Course;

@Repository
public interface CourseRepository extends JpaRepository<Course,Long> {
}
