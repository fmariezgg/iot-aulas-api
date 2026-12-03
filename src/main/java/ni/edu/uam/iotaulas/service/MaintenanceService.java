package ni.edu.uam.iotaulas.service;

import ni.edu.uam.iotaulas.dto.AssignRequest;
import ni.edu.uam.iotaulas.dto.MaintenanceCreateRequest;
import ni.edu.uam.iotaulas.dto.MaintenanceResponse;
import ni.edu.uam.iotaulas.dto.PageResponse;
import ni.edu.uam.iotaulas.exception.BusinessRuleException;
import ni.edu.uam.iotaulas.exception.NotFoundException;
import ni.edu.uam.iotaulas.model.AppUser;
import ni.edu.uam.iotaulas.model.Classroom;
import ni.edu.uam.iotaulas.model.Device;
import ni.edu.uam.iotaulas.model.MaintenanceRequest;
import ni.edu.uam.iotaulas.model.RequestPriority;
import ni.edu.uam.iotaulas.model.RequestStatus;
import ni.edu.uam.iotaulas.model.Role;
import ni.edu.uam.iotaulas.repository.AppUserRepository;
import ni.edu.uam.iotaulas.repository.ClassroomRepository;
import ni.edu.uam.iotaulas.repository.DeviceRepository;
import ni.edu.uam.iotaulas.repository.MaintenanceRequestRepository;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;

@Service
@Transactional(readOnly = true)
public class MaintenanceService {

    private final MaintenanceRequestRepository requests;
    private final ClassroomRepository classrooms;
    private final DeviceRepository devices;
    private final AppUserRepository users;
    private final AuditService audit;
    private final Clock clock;

    public MaintenanceService(MaintenanceRequestRepository requests, ClassroomRepository classrooms,
                              DeviceRepository devices, AppUserRepository users, AuditService audit, Clock clock) {
        this.requests = requests;
        this.classrooms = classrooms;
        this.devices = devices;
        this.users = users;
        this.audit = audit;
        this.clock = clock;
    }

    @Transactional
    public MaintenanceResponse create(MaintenanceCreateRequest request) {
        Classroom classroom = classrooms.findById(request.classroomId())
                .orElseThrow(() -> new NotFoundException("Classroom", request.classroomId()));
        AppUser creator = users.findById(request.createdBy())
                .orElseThrow(() -> new NotFoundException("User", request.createdBy()));
        if (!creator.isActive()) {
            throw new BusinessRuleException("USER_INACTIVE", "The requesting user is not active");
        }
        Device device = null;
        if (request.deviceId() != null) {
            device = devices.findById(request.deviceId())
                    .orElseThrow(() -> new NotFoundException("Device", request.deviceId()));
            if (!device.getClassroom().getId().equals(classroom.getId())) {
                throw new BusinessRuleException("DEVICE_NOT_IN_CLASSROOM",
                        "The device does not belong to the given classroom");
            }
        }
        RequestPriority priority = request.priority() != null ? request.priority() : RequestPriority.MEDIUM;
        String description = request.description() == null || request.description().isBlank()
                ? null : request.description().trim();
        MaintenanceRequest saved = requests.saveAndFlush(new MaintenanceRequest(classroom, device, creator, null,
                request.title().trim(), description, RequestStatus.OPEN, priority, Instant.now(clock)));
        audit.record(creator.getId(), "MAINTENANCE_CREATED", "maintenance_request", saved.getId(),
                "priority", priority.name());
        return toResponse(saved);
    }

    public PageResponse<MaintenanceResponse> list(RequestStatus status, Long assignedTo, Long classroomId,
                                                  int page, int size) {
        return PageResponse.from(requests.search(status, assignedTo, classroomId,
                Pagination.of(page, size, Sort.by(Sort.Direction.DESC, "id"))), this::toResponse);
    }

    public MaintenanceResponse get(Long id) {
        return toResponse(find(id));
    }

    @Transactional
    public MaintenanceResponse changeStatus(Long id, RequestStatus status) {
        MaintenanceRequest request = find(id);
        request.changeStatus(status, Instant.now(clock));
        audit.record(null, "MAINTENANCE_STATUS_CHANGED", "maintenance_request", id, "status", status.name());
        return toResponse(request);
    }

    /** Assigning a technician to an OPEN request also starts the work (IN_PROGRESS). */
    @Transactional
    public MaintenanceResponse assign(Long id, AssignRequest assign) {
        MaintenanceRequest request = find(id);
        AppUser technician = users.findById(assign.technicianId())
                .orElseThrow(() -> new NotFoundException("User", assign.technicianId()));
        if (technician.getRole() != Role.TECHNICIAN || !technician.isActive()) {
            throw new BusinessRuleException("TECHNICIAN_REQUIRED",
                    "The assignee must be an active user with the TECHNICIAN role");
        }
        Instant now = Instant.now(clock);
        request.assign(technician, now);
        if (request.getStatus() == RequestStatus.OPEN) {
            request.changeStatus(RequestStatus.IN_PROGRESS, now);
        }
        audit.record(null, "MAINTENANCE_ASSIGNED", "maintenance_request", id,
                "technicianId", technician.getId().toString());
        return toResponse(request);
    }

    private MaintenanceRequest find(Long id) {
        return requests.findById(id).orElseThrow(() -> new NotFoundException("MaintenanceRequest", id));
    }

    private MaintenanceResponse toResponse(MaintenanceRequest m) {
        Device d = m.getDevice();
        AppUser a = m.getAssignedTo();
        return new MaintenanceResponse(m.getId(), m.getClassroom().getId(), m.getClassroom().getCode(),
                d == null ? null : d.getId(), d == null ? null : d.getName(),
                m.getCreatedBy().getId(), m.getCreatedBy().getName(),
                a == null ? null : a.getId(), a == null ? null : a.getName(),
                m.getTitle(), m.getDescription(), m.getStatus(), m.getPriority(),
                m.getCreatedAt(), m.getUpdatedAt(), m.getResolvedAt());
    }
}
