package vn.elearning.backend_elearing.community.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import vn.elearning.backend_elearing.community.entity.Hashtag;

import java.util.Collection;
import java.util.List;

@Repository
public interface HashtagRepository extends JpaRepository<Hashtag, Long> {
    boolean existsByName(String name);

    List<Hashtag> findAllByNameIn(Collection<String> names);
}
