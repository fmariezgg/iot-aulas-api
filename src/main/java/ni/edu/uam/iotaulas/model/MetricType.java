package ni.edu.uam.iotaulas.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * Catalog of valid reading metrics. Rows are managed by Flyway migrations; the application only reads them.
 */
@Entity
@Table(name = "metric_type")
public class MetricType {

    @Id
    @Column(length = 50)
    private String code;

    @Column(name = "display_name", nullable = false, length = 100)
    private String displayName;

    @Column(length = 20)
    private String unit;

    @Column(name = "min_valid")
    private Double minValid;

    @Column(name = "max_valid")
    private Double maxValid;

    protected MetricType() {
    }

    public String getCode() { return code; }
    public String getDisplayName() { return displayName; }
    public String getUnit() { return unit; }
    public Double getMinValid() { return minValid; }
    public Double getMaxValid() { return maxValid; }
}
