package vn.elearning.backend_elearing.course.entity;

import jakarta.persistence.*;
import lombok.*;
import vn.elearning.backend_elearing.comon.entity.BaseEntity;
import vn.elearning.backend_elearing.course.enums.NoteTag;
import vn.elearning.backend_elearing.user.entity.User;

// Ghi chú cá nhân của người học tại một mốc trong bài học
@Entity
@Table(name = "notes")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Note extends BaseEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "content", nullable = false, columnDefinition = "TEXT")
    private String content;

    // Giây trong video; bài DOCUMENT là 0
    @Column(name = "video_timestamp", nullable = false)
    private int videoTimestamp;

    @Builder.Default
    @Enumerated(EnumType.STRING)
    @Column(name = "tag", nullable = false, length = 20)
    private NoteTag tag = NoteTag.IMPORTANT;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "lesson_id", nullable = false)
    private Lesson lesson;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;
}
