package ni.edu.uam.iotaulas.repository;

import ni.edu.uam.iotaulas.model.AppUser;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AppUserRepository extends JpaRepository<AppUser, Long> {
}
