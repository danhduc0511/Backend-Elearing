package vn.elearning.backend_elearing.community.entity;


import jakarta.persistence.*;
import lombok.*;
import vn.elearning.backend_elearing.comon.entity.BaseEntity;
import vn.elearning.backend_elearing.user.entity.User;

@Entity
@Table(name = "upvotes", uniqueConstraints = {
        @UniqueConstraint(name = "uk_upvotes_post_user", columnNames = {"post_id", "user_id"}),
        @UniqueConstraint(name = "uk_upvotes_comment_user", columnNames = {"comment_id", "user_id"})
})
@Getter
@Setter
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class Upvote extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "post_id")
    private Post post;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "comment_id")
    private Comment comment;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id",nullable = false)
    private User user;
}
