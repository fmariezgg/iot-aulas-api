package ni.edu.uam.iotaulas.repository;

import ni.edu.uam.iotaulas.model.Reading;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;

public interface ReadingRepository extends JpaRepository<Reading, Long> {

    Page<Reading> findByDeviceIdOrderByRecordedAtDescIdDesc(Long deviceId, Pageable pageable);

    /**
     * Upserts the newest value per (device, metric). The WHERE clause makes late or out-of-order readings
     * a no-op: an older recorded_at never overwrites a newer latest value.
     */
    @Modifying
    @Query(value = """
            INSERT INTO reading_latest (device_id, metric, reading_value, unit, recorded_at)
            VALUES (:deviceId, :metric, :value, :unit, :recordedAt)
            ON CONFLICT (device_id, metric) DO UPDATE
                SET reading_value = EXCLUDED.reading_value,
                    unit = EXCLUDED.unit,
                    recorded_at = EXCLUDED.recorded_at
                WHERE reading_latest.recorded_at <= EXCLUDED.recorded_at
            """, nativeQuery = true)
    void upsertLatest(@Param("deviceId") Long deviceId, @Param("metric") String metric,
                      @Param("value") double value, @Param("unit") String unit,
                      @Param("recordedAt") Instant recordedAt);
}
