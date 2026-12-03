package ni.edu.uam.iotaulas.repository;

import ni.edu.uam.iotaulas.model.AppUser;
import ni.edu.uam.iotaulas.model.Role;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AppUserRepository extends JpaRepository<AppUser, Long> {

    long countByActiveTrue();

    Page<AppUser> findByRole(Role role, Pageable pageable);
}
