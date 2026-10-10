package ni.edu.uam.iotaulas.repository;

import ni.edu.uam.iotaulas.model.Command;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CommandRepository extends JpaRepository<Command, Long> {
}
