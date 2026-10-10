package ni.edu.uam.iotaulas.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Size;

import java.time.Instant;

public record ReadingRequest(
        @NotBlank(message = "metric is required")
        @Size(max = 50, message = "metric must have at most 50 characters")
        String metric,

        @NotNull(message = "value is required")
        Double value,

        @Size(max = 20, message = "unit must have at most 20 characters")
        String unit,

        // Optional: defaults to the current instant when omitted.
        @PastOrPresent(message = "recordedAt cannot be in the future")
        Instant recordedAt
) {
}
