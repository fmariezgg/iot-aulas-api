package ni.edu.uam.iotaulas.repository;

import ni.edu.uam.iotaulas.model.Alert;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AlertRepository extends JpaRepository<Alert, Long> {

    boolean existsByRuleIdAndDeviceIdAndResolvedAtIsNull(Long ruleId, Long deviceId);

    long countByResolvedAtIsNull();

    /** open = true lists unresolved alerts, false lists resolved ones, null lists all. */
    @Query("select a from Alert a where (:deviceId is null or a.device.id = :deviceId) "
            + "and (:open is null or (:open = true and a.resolvedAt is null) "
            + "or (:open = false and a.resolvedAt is not null))")
    Page<Alert> search(@Param("open") Boolean open, @Param("deviceId") Long deviceId, Pageable pageable);
}
