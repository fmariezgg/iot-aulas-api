package ni.edu.uam.iotaulas.repository;

import ni.edu.uam.iotaulas.model.Device;
import ni.edu.uam.iotaulas.model.DeviceStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;

public interface DeviceRepository extends JpaRepository<Device, Long> {

    Page<Device> findByClassroomId(Long classroomId, Pageable pageable);

    long countByStatus(DeviceStatus status);

    /** ONLINE devices that never reported or have been silent since before the cutoff. */
    @Query("select count(d) from Device d where d.status = ni.edu.uam.iotaulas.model.DeviceStatus.ONLINE "
            + "and (d.lastSeenAt is null or d.lastSeenAt < :cutoff)")
    long countOnlineWithoutSignalSince(@Param("cutoff") Instant cutoff);

    /**
     * Atomic "last_seen_at = greatest(existing, seenAt)" so concurrent ingests never move it backwards
     * (a read-modify-write through the entity could lose an update).
     */
    @Modifying
    @Query(value = "UPDATE device SET last_seen_at = GREATEST(COALESCE(last_seen_at, :seenAt), :seenAt) WHERE id = :id",
            nativeQuery = true)
    int touchLastSeen(@Param("id") Long id, @Param("seenAt") Instant seenAt);
}
