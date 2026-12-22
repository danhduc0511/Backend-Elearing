package vn.elearning.backend_elearing.community.entity;

import jakarta.persistence.*;
import lombok.*;
import vn.elearning.backend_elearing.comon.entity.BaseEntity;
import vn.elearning.backend_elearing.community.enums.PostType;
import vn.elearning.backend_elearing.course.entity.Course;
import vn.elearning.backend_elearing.user.entity.User;

import java.util.LinkedHashSet;
import java.util.Set;

@Entity
@Table(name = "posts")
@Getter
@Setter
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class Post extends BaseEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "title", length = 255)
    private String title;

   @ManyToOne(fetch = FetchType.LAZY)
   @JoinColumn(name = "course_id")
   private Course course;

    @Column(name = "content", nullable = false, columnDefinition = "TEXT")
    private String content;

    @Column(name = "link_url", columnDefinition = "TEXT")
    private String linkUrl;

    @Column(name = "is_pinned", nullable = false)
    @Builder.Default
    private Boolean isPinned = false;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id",nullable = false)
    private User user;

    @OneToMany(mappedBy = "post", cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private Set<PostHashtag> postHashtags = new LinkedHashSet<>();

    @OneToMany(mappedBy = "post", cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private Set<PostCourse> courses = new LinkedHashSet<>();

    public  void addHashtag(Hashtag hashtag) {
        this.postHashtags.add(PostHashtag.builder()
                .hashtag(hashtag)
                .post(this)
                .build());
    }
    public void addCourse(Course course) {
        this.courses.add(PostCourse.builder()
                .course(course)
                .post(this)
                .build());
    }

    // Người này có dạy một trong các khóa của bài không
    public boolean isTaughtBy(Long userId) {
        return userId != null && courses.stream().anyMatch(postCourse -> postCourse.getCourse().isTaughtBy(userId));
    }

}
