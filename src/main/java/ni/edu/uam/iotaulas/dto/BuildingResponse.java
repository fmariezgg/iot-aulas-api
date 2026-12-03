package ni.edu.uam.iotaulas.dto;

import java.time.Instant;

public record BuildingResponse(Long id, String name, String address, Instant createdAt) {
}
