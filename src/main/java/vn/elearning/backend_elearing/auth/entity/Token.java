package vn.elearning.backend_elearing.auth.entity;

import jakarta.persistence.*;
import lombok.*;
import vn.elearning.backend_elearing.user.entity.User;

import java.time.Instant;

@Table(name = "tokens")
@Entity
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Token {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false,columnDefinition = "TEXT",unique = true)
    private String token;

    @ManyToOne
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Builder.Default
    @Column(nullable = false)
    private Boolean revoked = false;

    private Instant expiryDate;
}
