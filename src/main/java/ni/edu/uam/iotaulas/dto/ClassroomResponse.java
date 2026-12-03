package ni.edu.uam.iotaulas.dto;

public record ClassroomResponse(Long id, Long buildingId, String code, int floor, int capacity, boolean active) {
}
