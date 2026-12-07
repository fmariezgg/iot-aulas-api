package ni.edu.uam.iotaulas.dto;

import ni.edu.uam.iotaulas.model.RequestPriority;
import ni.edu.uam.iotaulas.model.RequestStatus;

import java.time.Instant;

public record MaintenanceResponse(Long id, Long classroomId, String classroomCode, Long deviceId, String deviceName,
                                  Long createdBy, String createdByName, Long assignedTo, String assignedToName,
                                  String title, String description, RequestStatus status, RequestPriority priority,
                                  Instant createdAt, Instant updatedAt, Instant resolvedAt) {
}
