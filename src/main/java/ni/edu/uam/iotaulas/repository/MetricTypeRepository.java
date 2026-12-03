package ni.edu.uam.iotaulas.repository;

import ni.edu.uam.iotaulas.model.MetricType;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MetricTypeRepository extends JpaRepository<MetricType, String> {
}
