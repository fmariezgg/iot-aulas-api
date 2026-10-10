package ni.edu.uam.iotaulas.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record BuildingRequest(
        @NotBlank(message = "name is required")
        @Size(max = 100, message = "name must have at most 100 characters")
        String name,

        @NotBlank(message = "address is required")
        @Size(max = 200, message = "address must have at most 200 characters")
        String address
) {
}
