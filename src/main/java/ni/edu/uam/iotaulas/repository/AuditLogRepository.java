package ni.edu.uam.iotaulas.repository;

import ni.edu.uam.iotaulas.model.AuditLog;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AuditLogRepository extends JpaRepository<AuditLog, Long> {
}
