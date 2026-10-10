package ni.edu.uam.iotaulas.repository;

import ni.edu.uam.iotaulas.model.Building;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BuildingRepository extends JpaRepository<Building, Long> {
}
