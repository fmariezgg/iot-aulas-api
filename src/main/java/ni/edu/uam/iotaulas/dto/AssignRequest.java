package ni.edu.uam.iotaulas.dto;

import jakarta.validation.constraints.NotNull;

public record AssignRequest(@NotNull(message = "technicianId is required") Long technicianId) {
}
