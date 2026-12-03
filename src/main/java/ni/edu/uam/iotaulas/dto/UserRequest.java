package ni.edu.uam.iotaulas.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import ni.edu.uam.iotaulas.model.Role;

public record UserRequest(
        @NotBlank(message = "name is required")
        @Size(max = 100, message = "name must have at most 100 characters")
        String name,

        @NotBlank(message = "email is required")
        @Email(message = "email must be a valid address")
        @Size(max = 150, message = "email must have at most 150 characters")
        String email,

        // Hashed with BCrypt before it is stored and never returned. BCrypt only reads the first 72 bytes.
        @NotBlank(message = "password is required")
        @Size(min = 8, max = 72, message = "password must have between 8 and 72 characters")
        String password,

        @NotNull(message = "role is required")
        Role role
) {
}
