package ni.edu.uam.iotaulas.repository;

import ni.edu.uam.iotaulas.model.Alert;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AlertRepository extends JpaRepository<Alert, Long> {
}
