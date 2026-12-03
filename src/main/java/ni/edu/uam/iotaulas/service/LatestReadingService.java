package ni.edu.uam.iotaulas.service;

import ni.edu.uam.iotaulas.dto.LatestReadingResponse;
import ni.edu.uam.iotaulas.exception.NotFoundException;
import ni.edu.uam.iotaulas.repository.DeviceRepository;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.util.List;

/** Reads the current value of each metric of a device from reading_latest (one row per metric). */
@Service
@Transactional(readOnly = true)
public class LatestReadingService {

    private final JdbcTemplate jdbc;
    private final DeviceRepository devices;

    public LatestReadingService(JdbcTemplate jdbc, DeviceRepository devices) {
        this.jdbc = jdbc;
        this.devices = devices;
    }

    public List<LatestReadingResponse> forDevice(Long deviceId) {
        if (!devices.existsById(deviceId)) {
            throw new NotFoundException("Device", deviceId);
        }
        return jdbc.query("""
                SELECT l.metric, m.display_name, COALESCE(l.unit, m.unit) AS unit, l.reading_value, l.recorded_at
                FROM reading_latest l JOIN metric_type m ON m.code = l.metric
                WHERE l.device_id = ? ORDER BY l.metric
                """, (rs, row) -> new LatestReadingResponse(rs.getString("metric"), rs.getString("display_name"),
                rs.getString("unit"), rs.getDouble("reading_value"),
                rs.getObject("recorded_at", OffsetDateTime.class).toInstant()), deviceId);
    }
}
