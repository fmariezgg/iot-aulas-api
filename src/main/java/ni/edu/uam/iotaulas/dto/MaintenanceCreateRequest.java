package ni.edu.uam.iotaulas.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import ni.edu.uam.iotaulas.model.RequestPriority;

public record MaintenanceCreateRequest(
        @NotNull(message = "classroomId is required") Long classroomId,
        // Optional: the specific device the request is about; it must belong to the classroom.
        Long deviceId,
        @NotNull(message = "createdBy is required") Long createdBy,
        @NotBlank(message = "title is required")
        @Size(max = 150, message = "title must have at most 150 characters") String title,
        @Size(max = 1000, message = "description must have at most 1000 characters") String description,
        // Optional: defaults to MEDIUM.
        RequestPriority priority
) {
}
