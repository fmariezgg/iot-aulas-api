package ni.edu.uam.iotaulas.demo;

import ni.edu.uam.iotaulas.dto.AlertRuleRequest;
import ni.edu.uam.iotaulas.dto.AssignRequest;
import ni.edu.uam.iotaulas.dto.BuildingRequest;
import ni.edu.uam.iotaulas.dto.BuildingResponse;
import ni.edu.uam.iotaulas.dto.ClassroomRequest;
import ni.edu.uam.iotaulas.dto.ClassroomResponse;
import ni.edu.uam.iotaulas.dto.CommandCreateRequest;
import ni.edu.uam.iotaulas.dto.CommandStatusRequest;
import ni.edu.uam.iotaulas.dto.DeviceRequest;
import ni.edu.uam.iotaulas.dto.DeviceResponse;
import ni.edu.uam.iotaulas.dto.MaintenanceCreateRequest;
import ni.edu.uam.iotaulas.dto.MaintenanceResponse;
import ni.edu.uam.iotaulas.dto.ReadingRequest;
import ni.edu.uam.iotaulas.dto.ScheduleRequest;
import ni.edu.uam.iotaulas.dto.UserRequest;
import ni.edu.uam.iotaulas.dto.UserResponse;
import ni.edu.uam.iotaulas.model.AlertOperator;
import ni.edu.uam.iotaulas.model.AlertSeverity;
import ni.edu.uam.iotaulas.model.CommandStatus;
import ni.edu.uam.iotaulas.model.DeviceStatus;
import ni.edu.uam.iotaulas.model.DeviceType;
import ni.edu.uam.iotaulas.model.RequestPriority;
import ni.edu.uam.iotaulas.model.RequestStatus;
import ni.edu.uam.iotaulas.model.Role;
import ni.edu.uam.iotaulas.repository.BuildingRepository;
import ni.edu.uam.iotaulas.service.AlertService;
import ni.edu.uam.iotaulas.service.BuildingService;
import ni.edu.uam.iotaulas.service.ClassroomService;
import ni.edu.uam.iotaulas.service.CommandService;
import ni.edu.uam.iotaulas.service.DeviceService;
import ni.edu.uam.iotaulas.service.MaintenanceService;
import ni.edu.uam.iotaulas.service.ReadingService;
import ni.edu.uam.iotaulas.service.ScheduleService;
import ni.edu.uam.iotaulas.service.UserService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

import java.time.DayOfWeek;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Sample campus for demos. Active only with the {@code demo} profile (run with
 * {@code SPRING_PROFILES_ACTIVE=dev,demo}); never in production or in the default test profile.
 * Everything goes through the real services, so the demo data obeys the same rules as user input.
 * Idempotent: it does nothing when buildings already exist.
 */
@Component
@Profile("demo")
public class DemoDataLoader implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DemoDataLoader.class);

    /** Demo-only password shared by every sample user. Not a secret: it only exists with the demo profile. */
    static final String DEMO_PASSWORD = "demo12345";

    private final BuildingRepository buildingRepository;
    private final UserService users;
    private final BuildingService buildings;
    private final ClassroomService classrooms;
    private final DeviceService devices;
    private final ReadingService readings;
    private final ScheduleService schedules;
    private final MaintenanceService maintenance;
    private final CommandService commands;
    private final AlertService alerts;
    private final ObjectMapper mapper;

    public DemoDataLoader(BuildingRepository buildingRepository, UserService users, BuildingService buildings,
                          ClassroomService classrooms, DeviceService devices, ReadingService readings,
                          ScheduleService schedules, MaintenanceService maintenance, CommandService commands,
                          AlertService alerts, ObjectMapper mapper) {
        this.buildingRepository = buildingRepository;
        this.users = users;
        this.buildings = buildings;
        this.classrooms = classrooms;
        this.devices = devices;
        this.readings = readings;
        this.schedules = schedules;
        this.maintenance = maintenance;
        this.commands = commands;
        this.alerts = alerts;
        this.mapper = mapper;
    }

    @Override
    public void run(ApplicationArguments args) {
        load();
    }

    public void load() {
        if (buildingRepository.count() > 0) {
            log.info("Demo data skipped: the database already has buildings");
            return;
        }
        UserResponse admin = user("Admin Demo", "admin@uam.edu.ni", Role.ADMIN);
        UserResponse ana = user("Ana Martínez", "ana.martinez@uam.edu.ni", Role.TEACHER);
        UserResponse carlos = user("Carlos Pérez", "carlos.perez@uam.edu.ni", Role.TEACHER);
        UserResponse luis = user("Luis Gómez", "luis.gomez@uam.edu.ni", Role.TECHNICIAN);
        user("Rosa Hernández", "rosa.hernandez@uam.edu.ni", Role.TECHNICIAN);
        user("María López", "maria.lopez@uam.edu.ni", Role.STUDENT);

        BuildingResponse central = buildings.create(new BuildingRequest("Edificio Central", "Campus Managua, módulo A"));
        BuildingResponse engineering = buildings.create(
                new BuildingRequest("Edificio de Ingeniería", "Campus Managua, módulo B"));
        ClassroomResponse a101 = classrooms.create(new ClassroomRequest(central.id(), "A-101", 1, 40));
        ClassroomResponse a102 = classrooms.create(new ClassroomRequest(central.id(), "A-102", 1, 35));
        ClassroomResponse a201 = classrooms.create(new ClassroomRequest(central.id(), "A-201", 2, 50));
        ClassroomResponse lab1 = classrooms.create(new ClassroomRequest(engineering.id(), "LAB-1", 1, 30));
        ClassroomResponse lab2 = classrooms.create(new ClassroomRequest(engineering.id(), "LAB-2", 2, 30));

        // Alert rule first, so the hot reading below opens an alert while the data is generated.
        alerts.createRule(new AlertRuleRequest("Temperatura alta", "temperature", null, AlertOperator.GT, 28.0,
                AlertSeverity.HIGH, admin.id()));
        alerts.createRule(new AlertRuleRequest("Humedad alta", "humidity", null, AlertOperator.GT, 75.0,
                AlertSeverity.MEDIUM, admin.id()));

        List<DeviceResponse> sensors = new ArrayList<>();
        DeviceResponse a101Ac = null;
        DeviceResponse a102Ac = null;
        for (ClassroomResponse room : List.of(a101, a102, a201, lab1, lab2)) {
            String slug = room.code().toLowerCase();
            for (DeviceType type : new DeviceType[] {DeviceType.TEMPERATURE, DeviceType.HUMIDITY,
                    DeviceType.OCCUPANCY, DeviceType.LIGHT}) {
                sensors.add(device(room, type, label(type), slug + "/" + type.name().toLowerCase(),
                        DeviceStatus.ONLINE));
            }
            DeviceResponse ac = device(room, DeviceType.ACTUATOR, "Aire acondicionado", slug + "/ac",
                    DeviceStatus.ONLINE);
            if (room == a101) {
                a101Ac = ac;
            } else if (room == a102) {
                a102Ac = ac;
            }
        }
        // A device in maintenance and one that is offline, to make the status panel interesting.
        device(lab2, DeviceType.CAMERA, "Cámara de pasillo", "lab-2/camera", DeviceStatus.MAINTENANCE);
        device(a201, DeviceType.TEMPERATURE, "Sensor de respaldo", "a-201/backup", DeviceStatus.OFFLINE);

        generateReadings(sensors, a101.id());

        schedules.create(new ScheduleRequest(a101.id(), ana.id(), "Redes de Computadoras", DayOfWeek.MONDAY,
                LocalTime.of(8, 0), LocalTime.of(10, 0)));
        schedules.create(new ScheduleRequest(a101.id(), carlos.id(), "Bases de Datos", DayOfWeek.MONDAY,
                LocalTime.of(10, 0), LocalTime.of(12, 0)));
        schedules.create(new ScheduleRequest(lab1.id(), ana.id(), "Servicios Web", DayOfWeek.WEDNESDAY,
                LocalTime.of(14, 0), LocalTime.of(16, 0)));
        schedules.create(new ScheduleRequest(a201.id(), carlos.id(), "Ingeniería de Software", DayOfWeek.FRIDAY,
                LocalTime.of(9, 0), LocalTime.of(11, 0)));

        maintenance.create(new MaintenanceCreateRequest(a102.id(), a102Ac.id(), ana.id(),
                "El aire acondicionado no enfría", "Lleva dos días encendido sin bajar la temperatura.",
                RequestPriority.HIGH));
        MaintenanceResponse inProgress = maintenance.create(new MaintenanceCreateRequest(lab2.id(), null, carlos.id(),
                "Revisar la cámara de pasillo", null, RequestPriority.LOW));
        maintenance.assign(inProgress.id(), new AssignRequest(luis.id()));
        maintenance.changeStatus(inProgress.id(), RequestStatus.IN_PROGRESS);

        var acknowledged = commands.create(new CommandCreateRequest(a101Ac.id(), ana.id(), "SET_TEMPERATURE",
                mapper.createObjectNode().put("temperature", 22)));
        commands.changeStatus(acknowledged.id(), new CommandStatusRequest(CommandStatus.SENT, null));
        commands.changeStatus(acknowledged.id(), new CommandStatusRequest(CommandStatus.ACKNOWLEDGED, null));
        commands.create(new CommandCreateRequest(a101Ac.id(), admin.id(), "TURN_OFF", null));

        log.info("Demo data loaded (every sample user has the password '{}')", DEMO_PASSWORD);
    }

    private UserResponse user(String name, String email, Role role) {
        return users.create(new UserRequest(name, email, DEMO_PASSWORD, role));
    }

    private DeviceResponse device(ClassroomResponse room, DeviceType type, String name, String topicTail,
                                  DeviceStatus status) {
        return devices.create(new DeviceRequest(room.id(), type, name, "uam/" + topicTail, status));
    }

    private static String label(DeviceType type) {
        return switch (type) {
            case TEMPERATURE -> "Sensor de temperatura";
            case HUMIDITY -> "Sensor de humedad";
            case OCCUPANCY -> "Sensor de ocupación";
            case LIGHT -> "Sensor de luz";
            case ACTUATOR -> "Actuador";
            case CAMERA -> "Cámara";
        };
    }

    /**
     * Two hours of readings every ten minutes (deterministic noise). Temperatures stay below the alert threshold,
     * except the last reading of the first classroom, which opens a "Temperatura alta" alert on purpose.
     */
    private void generateReadings(List<DeviceResponse> sensors, long hotClassroomId) {
        Random random = new Random(7);
        Instant now = Instant.now();
        boolean hotDone = false;
        for (DeviceResponse sensor : sensors) {
            String metric = switch (sensor.type()) {
                case TEMPERATURE -> "temperature";
                case HUMIDITY -> "humidity";
                case OCCUPANCY -> "occupancy";
                default -> "light";
            };
            for (int step = 12; step >= 0; step--) {
                double value = switch (sensor.type()) {
                    case TEMPERATURE -> 23 + random.nextDouble() * 3;
                    case HUMIDITY -> 50 + random.nextDouble() * 15;
                    case OCCUPANCY -> Math.round(random.nextDouble() * 30);
                    default -> 300 + Math.round(random.nextDouble() * 250);
                };
                if (!hotDone && step == 0 && sensor.type() == DeviceType.TEMPERATURE
                        && sensor.classroomId() == hotClassroomId) {
                    value = 31.2;
                    hotDone = true;
                }
                readings.create(sensor.id(), new ReadingRequest(metric, Math.round(value * 10) / 10.0,
                        unit(sensor.type()), now.minus(Duration.ofMinutes(10L * step))));
            }
        }
    }

    private static String unit(DeviceType type) {
        return switch (type) {
            case TEMPERATURE -> "C";
            case HUMIDITY -> "%";
            case OCCUPANCY -> "personas";
            default -> "lux";
        };
    }
}
