package vn.elearning.backend_elearing.course.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.Array;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;

// Vector ý nghĩa của khóa học, tách khỏi Course để truy vấn khóa thường không phải kéo theo
@Entity
@Table(name = "course_embeddings")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class CourseEmbedding {

    // Bằng cột vector(768) trong V40
    public static final int DIMENSIONS = 768;

    @Id
    @Column(name = "course_id", nullable = false, updatable = false)
    private Long courseId;

    @JdbcTypeCode(SqlTypes.VECTOR)
    @Array(length = DIMENSIONS)
    @Column(name = "embedding", nullable = false)
    private float[] embedding;

    @Column(name = "content_hash", nullable = false, length = 64)
    private String contentHash;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;
}
