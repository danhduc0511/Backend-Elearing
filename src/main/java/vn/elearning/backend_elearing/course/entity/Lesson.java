package vn.elearning.backend_elearing.course.entity;

import jakarta.persistence.*;
import lombok.*;
import vn.elearning.backend_elearing.comon.entity.BaseEntity;
import vn.elearning.backend_elearing.course.enums.LessonType;

@Entity
@Table(name = "lessions")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Lesson extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id", nullable = false, updatable = false)
    private Long id;

    @Column(name = "title", nullable = false, length = 255)
    private String title;

    @Column(name = "description", length = 255)
    private String description;

    @Column(name = "order_index", nullable = false)
    private int orderIndex;

    @Builder.Default
    @Enumerated(EnumType.STRING)
    @Column(name = "lession_type", nullable = false, length = 20)
    private LessonType lessionType = LessonType.VIDEO;

    @Column(name = "video_url", length = 2048)
    private String videoUrl;

    @Column(name = "markdown_content", columnDefinition = "TEXT")
    private String markdownContent;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "chapter_id", nullable = false)
    private Chapter chapter;
}
