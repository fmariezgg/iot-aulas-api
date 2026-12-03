package ni.edu.uam.iotaulas.repository;

import ni.edu.uam.iotaulas.model.AlertRule;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AlertRuleRepository extends JpaRepository<AlertRule, Long> {
}
