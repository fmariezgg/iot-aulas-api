package ni.edu.uam.iotaulas.service;

import ni.edu.uam.iotaulas.dto.DashboardResponse;
import ni.edu.uam.iotaulas.model.CommandStatus;
import ni.edu.uam.iotaulas.model.DeviceStatus;
import ni.edu.uam.iotaulas.model.RequestStatus;
import ni.edu.uam.iotaulas.repository.AlertRepository;
import ni.edu.uam.iotaulas.repository.AppUserRepository;
import ni.edu.uam.iotaulas.repository.BuildingRepository;
import ni.edu.uam.iotaulas.repository.ClassroomRepository;
import ni.edu.uam.iotaulas.repository.CommandRepository;
import ni.edu.uam.iotaulas.repository.DeviceRepository;
import ni.edu.uam.iotaulas.repository.MaintenanceRequestRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

@Service
@Transactional(readOnly = true)
public class DashboardService {

    /** An ONLINE device that has not reported for this long is counted as "without signal". */
    static final Duration STALE_AFTER = Duration.ofMinutes(15);

    private final BuildingRepository buildings;
    private final ClassroomRepository classrooms;
    private final DeviceRepository devices;
    private final AlertRepository alerts;
    private final MaintenanceRequestRepository requests;
    private final CommandRepository commands;
    private final AppUserRepository users;
    private final Clock clock;

    public DashboardService(BuildingRepository buildings, ClassroomRepository classrooms, DeviceRepository devices,
                            AlertRepository alerts, MaintenanceRequestRepository requests,
                            CommandRepository commands, AppUserRepository users, Clock clock) {
        this.buildings = buildings;
        this.classrooms = classrooms;
        this.devices = devices;
        this.alerts = alerts;
        this.requests = requests;
        this.commands = commands;
        this.users = users;
        this.clock = clock;
    }

    public DashboardResponse summary() {
        Map<DeviceStatus, Long> byStatus = new EnumMap<>(DeviceStatus.class);
        for (DeviceStatus status : DeviceStatus.values()) {
            byStatus.put(status, devices.countByStatus(status));
        }
        return new DashboardResponse(buildings.count(), classrooms.count(), devices.count(), byStatus,
                devices.countOnlineWithoutSignalSince(Instant.now(clock).minus(STALE_AFTER)),
                alerts.countByResolvedAtIsNull(),
                requests.countByStatusIn(List.of(RequestStatus.OPEN, RequestStatus.IN_PROGRESS)),
                commands.countByStatusIn(List.of(CommandStatus.PENDING, CommandStatus.SENT)),
                users.countByActiveTrue());
    }
}
