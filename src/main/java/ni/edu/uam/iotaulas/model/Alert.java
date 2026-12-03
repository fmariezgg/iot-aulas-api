package ni.edu.uam.iotaulas.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.time.Instant;

/** An incident generated when a reading met an alert rule. resolvedAt == null means the alert is open. */
@Entity
@Table(name = "alert")
public class Alert {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "rule_id", nullable = false)
    private AlertRule rule;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "device_id", nullable = false)
    private Device device;

    @Column(name = "observed_value", nullable = false)
    private double observedValue;

    @Column(name = "triggered_at", nullable = false)
    private Instant triggeredAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "acknowledged_by")
    private AppUser acknowledgedBy;

    @Column(name = "acknowledged_at")
    private Instant acknowledgedAt;

    @Column(name = "resolved_at")
    private Instant resolvedAt;

    protected Alert() {
    }

    public Alert(AlertRule rule, Device device, double observedValue, Instant triggeredAt) {
        this.rule = rule;
        this.device = device;
        this.observedValue = observedValue;
        this.triggeredAt = triggeredAt;
    }

    public Long getId() { return id; }
    public AlertRule getRule() { return rule; }
    public Device getDevice() { return device; }
    public double getObservedValue() { return observedValue; }
    public Instant getTriggeredAt() { return triggeredAt; }
    public AppUser getAcknowledgedBy() { return acknowledgedBy; }
    public Instant getAcknowledgedAt() { return acknowledgedAt; }
    public Instant getResolvedAt() { return resolvedAt; }

    public void acknowledge(AppUser user, Instant at) {
        this.acknowledgedBy = user;
        this.acknowledgedAt = at;
    }

    public void resolve(Instant at) {
        this.resolvedAt = at;
    }
}
