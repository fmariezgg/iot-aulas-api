package ni.edu.uam.iotaulas.dto;

import jakarta.validation.constraints.NotNull;

public record AcknowledgeRequest(@NotNull(message = "userId is required") Long userId) {
}
