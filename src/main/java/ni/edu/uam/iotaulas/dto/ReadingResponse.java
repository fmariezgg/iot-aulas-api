package ni.edu.uam.iotaulas.dto;

import java.time.Instant;

public record ReadingResponse(Long id, Long deviceId, String metric, double value,
                              String unit, Instant recordedAt) {
}
