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

import java.time.Instant;

// Maps the REQUEST entity of the ER model (renamed to avoid clashing with HTTP "request" concepts).
@Entity
@Table(name = "maintenance_request")
public class MaintenanceRequest {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "classroom_id", nullable = false)
    private Classroom classroom;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "device_id")
    private Device device;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "created_by", nullable = false)
    private AppUser createdBy;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "assigned_to")
    private AppUser assignedTo;

    @Column(nullable = false, length = 150)
    private String title;

    @Column(length = 1000)
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private RequestStatus status;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private RequestPriority priority;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Column(name = "resolved_at")
    private Instant resolvedAt;

    protected MaintenanceRequest() {
    }

    public MaintenanceRequest(Classroom classroom, Device device, AppUser createdBy, AppUser assignedTo,
                              String title, String description, RequestStatus status,
                              RequestPriority priority, Instant createdAt) {
        this.classroom = classroom;
        this.device = device;
        this.createdBy = createdBy;
        this.assignedTo = assignedTo;
        this.title = title;
        this.description = description;
        this.status = status;
        this.priority = priority;
        this.createdAt = createdAt;
        this.updatedAt = createdAt;
    }

    public Long getId() { return id; }
    public Classroom getClassroom() { return classroom; }
    public Device getDevice() { return device; }
    public AppUser getCreatedBy() { return createdBy; }
    public AppUser getAssignedTo() { return assignedTo; }
    public String getTitle() { return title; }
    public String getDescription() { return description; }
    public RequestStatus getStatus() { return status; }
    public RequestPriority getPriority() { return priority; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public Instant getResolvedAt() { return resolvedAt; }

    public void assign(AppUser technician, Instant now) {
        this.assignedTo = technician;
        this.updatedAt = now;
    }

    /**
     * Moves the request to a new status. resolved_at is set only while the request is RESOLVED or CLOSED,
     * which is the rule the ck_mreq_resolved constraint enforces in the database.
     */
    public void changeStatus(RequestStatus newStatus, Instant now) {
        this.status = newStatus;
        this.updatedAt = now;
        boolean finished = newStatus == RequestStatus.RESOLVED || newStatus == RequestStatus.CLOSED;
        if (!finished) {
            this.resolvedAt = null;
        } else if (this.resolvedAt == null) {
            this.resolvedAt = now;
        }
    }
}
