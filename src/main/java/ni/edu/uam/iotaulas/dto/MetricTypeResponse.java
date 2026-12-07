package ni.edu.uam.iotaulas.dto;

public record MetricTypeResponse(String code, String displayName, String unit, Double minValid, Double maxValid) {
}
