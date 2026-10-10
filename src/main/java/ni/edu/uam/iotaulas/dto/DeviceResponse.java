package ni.edu.uam.iotaulas.dto;

import ni.edu.uam.iotaulas.model.DeviceStatus;
import ni.edu.uam.iotaulas.model.DeviceType;

public record DeviceResponse(Long id, Long classroomId, DeviceType type, String name,
                             String mqttTopic, DeviceStatus status) {
}
