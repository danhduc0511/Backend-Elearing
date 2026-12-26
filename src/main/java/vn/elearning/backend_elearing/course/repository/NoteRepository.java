package vn.elearning.backend_elearing.course.repository;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import vn.elearning.backend_elearing.course.entity.Note;

import java.util.List;
import java.util.Optional;

public interface NoteRepository extends JpaRepository<Note, Long> {

    // Ghi chú của một người, mới nhất trước; courseId null thì lấy mọi khóa
    @Query("""
            SELECT n FROM Note n
            JOIN FETCH n.lesson l
            JOIN FETCH l.chapter ch
            JOIN FETCH ch.course c
            WHERE n.user.id = :userId AND (:courseId IS NULL OR c.id = :courseId)
            ORDER BY n.createdAt DESC, n.id DESC
            """)
    List<Note> findMine(@Param("userId") Long userId, @Param("courseId") Long courseId, Pageable pageable);

    @Query("""
            SELECT n FROM Note n
            JOIN FETCH n.lesson l
            JOIN FETCH l.chapter ch
            JOIN FETCH ch.course
            WHERE n.id = :id AND n.user.id = :userId
            """)
    Optional<Note> findMineById(@Param("id") Long id, @Param("userId") Long userId);
}
