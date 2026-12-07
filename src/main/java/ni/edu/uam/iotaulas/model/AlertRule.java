package ni.edu.uam.iotaulas.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/** Threshold rule on a metric. A null device means the rule applies to every device. */
@Entity
@Table(name = "alert_rule")
public class AlertRule {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 100)
    private String name;

    // References metric_type.code; kept as text like Reading.metric.
    @Column(nullable = false, length = 50)
    private String metric;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "device_id")
    private Device device;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 3)
    private AlertOperator operator;

    @Column(nullable = false)
    private double threshold;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private AlertSeverity severity = AlertSeverity.MEDIUM;

    @Column(nullable = false)
    private boolean active = true;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "created_by", nullable = false)
    private AppUser createdBy;

    protected AlertRule() {
    }

    public AlertRule(String name, String metric, Device device, AlertOperator operator, double threshold,
                     AlertSeverity severity, AppUser createdBy) {
        this.name = name;
        this.metric = metric;
        this.device = device;
        this.operator = operator;
        this.threshold = threshold;
        this.severity = severity;
        this.createdBy = createdBy;
    }

    public Long getId() { return id; }
    public String getName() { return name; }
    public String getMetric() { return metric; }
    public Device getDevice() { return device; }
    public AlertOperator getOperator() { return operator; }
    public double getThreshold() { return threshold; }
    public AlertSeverity getSeverity() { return severity; }
    public boolean isActive() { return active; }
    public AppUser getCreatedBy() { return createdBy; }

    public void setActive(boolean active) {
        this.active = active;
    }
}
