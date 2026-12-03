package ni.edu.uam.iotaulas.service;

import ni.edu.uam.iotaulas.dto.DeviceRequest;
import ni.edu.uam.iotaulas.dto.DeviceResponse;
import ni.edu.uam.iotaulas.exception.NotFoundException;
import ni.edu.uam.iotaulas.model.Classroom;
import ni.edu.uam.iotaulas.model.Device;
import ni.edu.uam.iotaulas.model.DeviceStatus;
import ni.edu.uam.iotaulas.repository.ClassroomRepository;
import ni.edu.uam.iotaulas.repository.DeviceRepository;
import ni.edu.uam.iotaulas.dto.PageResponse;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;


@Service
@Transactional(readOnly = true)
public class DeviceService {

    private final DeviceRepository devices;
    private final ClassroomRepository classrooms;
    private final AuditService audit;

    public DeviceService(DeviceRepository devices, ClassroomRepository classrooms, AuditService audit) {
        this.devices = devices;
        this.classrooms = classrooms;
        this.audit = audit;
    }

    @Transactional
    public DeviceResponse changeStatus(Long id, DeviceStatus status) {
        Device device = devices.findById(id).orElseThrow(() -> new NotFoundException("Device", id));
        device.setStatus(status);
        audit.record(null, "DEVICE_STATUS_CHANGED", "device", id, "status", status.name());
        return toResponse(device);
    }

    @Transactional
    public DeviceResponse create(DeviceRequest request) {
        Classroom classroom = classrooms.findById(request.classroomId())
                .orElseThrow(() -> new NotFoundException("Classroom", request.classroomId()));
        DeviceStatus status = request.status() != null ? request.status() : DeviceStatus.OFFLINE;
        Device saved = devices.save(
                new Device(classroom, request.type(), request.name(), request.mqttTopic(), status));
        return toResponse(saved);
    }

    public PageResponse<DeviceResponse> list(Long classroomId, int page, int size) {
        var pageable = Pagination.of(page, size, Sort.by("id"));
        return PageResponse.from(classroomId == null
                ? devices.findAll(pageable) : devices.findByClassroomId(classroomId, pageable), this::toResponse);
    }

    public DeviceResponse get(Long id) {
        return toResponse(devices.findById(id).orElseThrow(() -> new NotFoundException("Device", id)));
    }

    private DeviceResponse toResponse(Device d) {
        return new DeviceResponse(d.getId(), d.getClassroom().getId(), d.getType(), d.getName(),
                d.getMqttTopic(), d.getStatus(), d.getLastSeenAt(), d.getCreatedAt());
    }
}
