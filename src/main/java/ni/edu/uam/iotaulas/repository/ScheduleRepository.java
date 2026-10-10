package ni.edu.uam.iotaulas.repository;

import ni.edu.uam.iotaulas.model.Schedule;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ScheduleRepository extends JpaRepository<Schedule, Long> {
}
