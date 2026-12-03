package ni.edu.uam.iotaulas.repository;

import ni.edu.uam.iotaulas.model.AuditLog;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;

public interface AuditLogRepository extends JpaRepository<AuditLog, Long> {

    @Query("select a from AuditLog a where (:entityType is null or a.entityType = :entityType)")
    Page<AuditLog> search(@Param("entityType") String entityType, Pageable pageable);

    /** Bulk delete for the retention job: one statement, no entity loading. */
    @Modifying
    @Query("delete from AuditLog a where a.createdAt < :cutoff")
    int deleteOlderThan(@Param("cutoff") Instant cutoff);
}
