package ni.edu.uam.iotaulas.dto;

import java.time.Instant;

public record LatestReadingResponse(String metric, String displayName, String unit, double value,
                                    Instant recordedAt) {
}
