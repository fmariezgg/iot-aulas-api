package ni.edu.uam.iotaulas.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record ClassroomRequest(
        @NotNull(message = "buildingId is required")
        Long buildingId,

        @NotBlank(message = "code is required")
        @Size(max = 30, message = "code must have at most 30 characters")
        String code,

        @Min(value = 0, message = "floor must be 0 or greater")
        int floor,

        @Positive(message = "capacity must be greater than zero")
        int capacity
) {
}
