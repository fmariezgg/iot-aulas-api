package ni.edu.uam.iotaulas.repository;

import ni.edu.uam.iotaulas.model.Device;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DeviceRepository extends JpaRepository<Device, Long> {
}
