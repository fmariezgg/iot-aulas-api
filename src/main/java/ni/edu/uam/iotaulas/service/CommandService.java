package ni.edu.uam.iotaulas.service;

import ni.edu.uam.iotaulas.dto.CommandCreateRequest;
import ni.edu.uam.iotaulas.dto.CommandResponse;
import ni.edu.uam.iotaulas.dto.CommandStatusRequest;
import ni.edu.uam.iotaulas.dto.PageResponse;
import ni.edu.uam.iotaulas.exception.BusinessRuleException;
import ni.edu.uam.iotaulas.exception.NotFoundException;
import ni.edu.uam.iotaulas.model.AppUser;
import ni.edu.uam.iotaulas.model.Command;
import ni.edu.uam.iotaulas.model.CommandStatus;
import ni.edu.uam.iotaulas.model.Device;
import ni.edu.uam.iotaulas.model.DeviceStatus;
import ni.edu.uam.iotaulas.model.DeviceType;
import ni.edu.uam.iotaulas.repository.AppUserRepository;
import ni.edu.uam.iotaulas.repository.CommandRepository;
import ni.edu.uam.iotaulas.repository.DeviceRepository;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.time.Clock;
import java.time.Instant;

/**
 * Commands are recorded and tracked here; publishing them to the MQTT broker is still on the roadmap, so the
 * SENT/ACKNOWLEDGED/FAILED transitions are driven through the status endpoint for now.
 */
@Service
@Transactional(readOnly = true)
public class CommandService {

    private final CommandRepository commands;
    private final DeviceRepository devices;
    private final AppUserRepository users;
    private final AuditService audit;
    private final ObjectMapper mapper;
    private final Clock clock;

    public CommandService(CommandRepository commands, DeviceRepository devices, AppUserRepository users,
                          AuditService audit, ObjectMapper mapper, Clock clock) {
        this.commands = commands;
        this.devices = devices;
        this.users = users;
        this.audit = audit;
        this.mapper = mapper;
        this.clock = clock;
    }

    @Transactional
    public CommandResponse create(CommandCreateRequest request) {
        Device device = devices.findById(request.deviceId())
                .orElseThrow(() -> new NotFoundException("Device", request.deviceId()));
        AppUser issuer = users.findById(request.issuedBy())
                .orElseThrow(() -> new NotFoundException("User", request.issuedBy()));
        if (!issuer.isActive()) {
            throw new BusinessRuleException("USER_INACTIVE", "The issuing user is not active");
        }
        if (device.getStatus() == DeviceStatus.RETIRED) {
            throw new BusinessRuleException("DEVICE_RETIRED", "Commands cannot be sent to a retired device");
        }
        if (device.getType() != DeviceType.ACTUATOR) {
            throw new BusinessRuleException("DEVICE_NOT_ACTUATOR", "Only actuators accept commands");
        }
        JsonNode payload = request.payload();
        if (payload != null && !payload.isNull() && !payload.isObject()) {
            throw new BusinessRuleException("INVALID_PAYLOAD", "payload must be a JSON object");
        }
        String payloadText = payload == null || payload.isNull() ? null : payload.toString();
        Command saved = commands.saveAndFlush(new Command(device, issuer, request.type().trim(), payloadText,
                CommandStatus.PENDING, Instant.now(clock)));
        audit.record(issuer.getId(), "COMMAND_ISSUED", "command", saved.getId(),
                "type", saved.getType(), "deviceId", device.getId().toString());
        return toResponse(saved);
    }

    public PageResponse<CommandResponse> list(Long deviceId, CommandStatus status, int page, int size) {
        return PageResponse.from(commands.search(deviceId, status,
                Pagination.of(page, size, Sort.by(Sort.Direction.DESC, "id"))), this::toResponse);
    }

    public CommandResponse get(Long id) {
        return toResponse(find(id));
    }

    /** PENDING -> SENT -> ACKNOWLEDGED, and PENDING/SENT -> FAILED (with a reason). */
    @Transactional
    public CommandResponse changeStatus(Long id, CommandStatusRequest request) {
        Command command = find(id);
        CommandStatus from = command.getStatus();
        CommandStatus to = request.status();
        Instant now = Instant.now(clock);
        switch (to) {
            case SENT -> {
                requireFrom(from, to, CommandStatus.PENDING);
                command.markSent(now);
            }
            case ACKNOWLEDGED -> {
                requireFrom(from, to, CommandStatus.SENT);
                command.markAcknowledged(now);
            }
            case FAILED -> {
                requireFrom(from, to, CommandStatus.PENDING, CommandStatus.SENT);
                if (request.errorMessage() == null || request.errorMessage().isBlank()) {
                    throw new BusinessRuleException("ERROR_MESSAGE_REQUIRED",
                            "errorMessage is required when a command fails");
                }
                command.markFailed(request.errorMessage().trim());
            }
            default -> throw new BusinessRuleException("INVALID_TRANSITION",
                    "A command cannot go back to " + to);
        }
        audit.record(command.getIssuedBy().getId(), "COMMAND_" + to.name(), "command", id);
        return toResponse(command);
    }

    private static void requireFrom(CommandStatus from, CommandStatus to, CommandStatus... allowed) {
        for (CommandStatus candidate : allowed) {
            if (candidate == from) {
                return;
            }
        }
        throw new BusinessRuleException("INVALID_TRANSITION", "A " + from + " command cannot become " + to);
    }

    private Command find(Long id) {
        return commands.findById(id).orElseThrow(() -> new NotFoundException("Command", id));
    }

    private CommandResponse toResponse(Command c) {
        JsonNode payload = c.getPayload() == null ? null : mapper.readTree(c.getPayload());
        return new CommandResponse(c.getId(), c.getDevice().getId(), c.getDevice().getName(),
                c.getIssuedBy().getId(), c.getIssuedBy().getName(), c.getType(), payload, c.getStatus(),
                c.getIssuedAt(), c.getSentAt(), c.getAcknowledgedAt(), c.getErrorMessage());
    }
}
