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
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;

@Entity
@Table(name = "command")
public class Command {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "device_id", nullable = false)
    private Device device;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "issued_by", nullable = false)
    private AppUser issuedBy;

    @Column(nullable = false, length = 50)
    private String type;

    // JSONB column; the attribute holds the raw JSON text.
    @JdbcTypeCode(SqlTypes.JSON)
    private String payload;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private CommandStatus status;

    @Column(name = "issued_at", nullable = false)
    private Instant issuedAt;

    @Column(name = "sent_at")
    private Instant sentAt;

    @Column(name = "acknowledged_at")
    private Instant acknowledgedAt;

    @Column(name = "error_message", length = 500)
    private String errorMessage;

    protected Command() {
    }

    public Command(Device device, AppUser issuedBy, String type, String payload, CommandStatus status, Instant issuedAt) {
        this.device = device;
        this.issuedBy = issuedBy;
        this.type = type;
        this.payload = payload;
        this.status = status;
        this.issuedAt = issuedAt;
    }

    public Long getId() { return id; }
    public Device getDevice() { return device; }
    public AppUser getIssuedBy() { return issuedBy; }
    public String getType() { return type; }
    public String getPayload() { return payload; }
    public CommandStatus getStatus() { return status; }
    public Instant getIssuedAt() { return issuedAt; }
    public Instant getSentAt() { return sentAt; }
    public Instant getAcknowledgedAt() { return acknowledgedAt; }
    public String getErrorMessage() { return errorMessage; }

    /** The command was published to the broker. */
    public void markSent(Instant at) {
        this.status = CommandStatus.SENT;
        this.sentAt = at;
    }

    /** The device confirmed the command. */
    public void markAcknowledged(Instant at) {
        this.status = CommandStatus.ACKNOWLEDGED;
        this.acknowledgedAt = at;
    }

    /** The command could not be delivered or the device reported an error. */
    public void markFailed(String reason) {
        this.status = CommandStatus.FAILED;
        this.errorMessage = reason;
    }
}
