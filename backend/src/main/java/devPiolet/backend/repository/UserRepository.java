package devPiolet.backend.repository;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

import devPiolet.backend.entity.User;

public interface UserRepository extends JpaRepository<User, UUID> {
    
    Optional<User> findByGithubId(Long githubId);
}
