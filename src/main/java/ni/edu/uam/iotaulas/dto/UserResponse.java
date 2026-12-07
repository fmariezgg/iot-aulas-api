package ni.edu.uam.iotaulas.dto;

import ni.edu.uam.iotaulas.model.Role;

import java.time.Instant;

/** Deliberately has no password or hash field. */
public record UserResponse(Long id, String name, String email, Role role, boolean active, Instant createdAt) {
}
