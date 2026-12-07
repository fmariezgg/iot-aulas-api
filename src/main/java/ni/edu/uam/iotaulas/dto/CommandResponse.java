package ni.edu.uam.iotaulas.dto;

import ni.edu.uam.iotaulas.model.CommandStatus;
import tools.jackson.databind.JsonNode;

import java.time.Instant;

public record CommandResponse(Long id, Long deviceId, String deviceName, Long issuedBy, String issuedByName,
                              String type, JsonNode payload, CommandStatus status, Instant issuedAt,
                              Instant sentAt, Instant acknowledgedAt, String errorMessage) {
}
