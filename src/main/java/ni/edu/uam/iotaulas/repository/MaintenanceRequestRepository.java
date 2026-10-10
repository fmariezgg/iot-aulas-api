package ni.edu.uam.iotaulas.repository;

import ni.edu.uam.iotaulas.model.MaintenanceRequest;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MaintenanceRequestRepository extends JpaRepository<MaintenanceRequest, Long> {
}
