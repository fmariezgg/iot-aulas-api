package ni.edu.uam.iotaulas.repository;

import ni.edu.uam.iotaulas.model.AlertRule;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface AlertRuleRepository extends JpaRepository<AlertRule, Long> {

    /** Active rules for a metric that apply to every device or specifically to this one. */
    @Query("select r from AlertRule r where r.active = true and r.metric = :metric "
            + "and (r.device is null or r.device.id = :deviceId)")
    List<AlertRule> findApplicable(@Param("metric") String metric, @Param("deviceId") Long deviceId);
}
