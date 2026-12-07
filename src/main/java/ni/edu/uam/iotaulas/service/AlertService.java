package ni.edu.uam.iotaulas.service;

import ni.edu.uam.iotaulas.dto.AlertResponse;
import ni.edu.uam.iotaulas.dto.AlertRuleRequest;
import ni.edu.uam.iotaulas.dto.AlertRuleResponse;
import ni.edu.uam.iotaulas.dto.PageResponse;
import ni.edu.uam.iotaulas.exception.BusinessRuleException;
import ni.edu.uam.iotaulas.exception.NotFoundException;
import ni.edu.uam.iotaulas.model.Alert;
import ni.edu.uam.iotaulas.model.AlertRule;
import ni.edu.uam.iotaulas.model.AlertSeverity;
import ni.edu.uam.iotaulas.model.AppUser;
import ni.edu.uam.iotaulas.model.Device;
import ni.edu.uam.iotaulas.repository.AlertRepository;
import ni.edu.uam.iotaulas.repository.AlertRuleRepository;
import ni.edu.uam.iotaulas.repository.AppUserRepository;
import ni.edu.uam.iotaulas.repository.DeviceRepository;
import ni.edu.uam.iotaulas.repository.MetricTypeRepository;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;

@Service
@Transactional(readOnly = true)
public class AlertService {

    private final AlertRuleRepository rules;
    private final AlertRepository alerts;
    private final DeviceRepository devices;
    private final AppUserRepository users;
    private final MetricTypeRepository metricTypes;
    private final AuditService audit;
    private final Clock clock;

    public AlertService(AlertRuleRepository rules, AlertRepository alerts, DeviceRepository devices,
                        AppUserRepository users, MetricTypeRepository metricTypes, AuditService audit, Clock clock) {
        this.rules = rules;
        this.alerts = alerts;
        this.devices = devices;
        this.users = users;
        this.metricTypes = metricTypes;
        this.audit = audit;
        this.clock = clock;
    }

    // ------------------------------------------------------------------ rules

    @Transactional
    public AlertRuleResponse createRule(AlertRuleRequest request) {
        String metric = request.metric().trim();
        if (!metricTypes.existsById(metric)) {
            throw new BusinessRuleException("UNKNOWN_METRIC", "Unknown metric '" + metric + "'");
        }
        AppUser creator = activeUser(request.createdBy());
        Device device = request.deviceId() == null ? null : devices.findById(request.deviceId())
                .orElseThrow(() -> new NotFoundException("Device", request.deviceId()));
        AlertSeverity severity = request.severity() != null ? request.severity() : AlertSeverity.MEDIUM;
        AlertRule saved = rules.save(new AlertRule(request.name().trim(), metric, device, request.operator(),
                request.threshold(), severity, creator));
        audit.record(creator.getId(), "ALERT_RULE_CREATED", "alert_rule", saved.getId(), "metric", metric);
        return toResponse(saved);
    }

    public PageResponse<AlertRuleResponse> listRules(int page, int size) {
        return PageResponse.from(rules.findAll(Pagination.of(page, size, Sort.by("id"))), this::toResponse);
    }

    @Transactional
    public AlertRuleResponse setRuleActive(Long id, boolean active) {
        AlertRule rule = rules.findById(id).orElseThrow(() -> new NotFoundException("AlertRule", id));
        rule.setActive(active);
        audit.record(null, active ? "ALERT_RULE_ENABLED" : "ALERT_RULE_DISABLED", "alert_rule", id);
        return toResponse(rule);
    }

    // ----------------------------------------------------------------- alerts

    public PageResponse<AlertResponse> listAlerts(Boolean open, Long deviceId, int page, int size) {
        return PageResponse.from(alerts.search(open, deviceId,
                Pagination.of(page, size, Sort.by(Sort.Direction.DESC, "triggeredAt", "id"))), this::toResponse);
    }

    @Transactional
    public AlertResponse acknowledge(Long id, Long userId) {
        Alert alert = findAlert(id);
        AppUser user = activeUser(userId);
        if (alert.getAcknowledgedAt() != null) {
            throw new BusinessRuleException("ALREADY_ACKNOWLEDGED", "The alert is already acknowledged");
        }
        alert.acknowledge(user, Instant.now(clock));
        audit.record(user.getId(), "ALERT_ACKNOWLEDGED", "alert", id);
        return toResponse(alert);
    }

    @Transactional
    public AlertResponse resolve(Long id) {
        Alert alert = findAlert(id);
        if (alert.getResolvedAt() != null) {
            throw new BusinessRuleException("ALREADY_RESOLVED", "The alert is already resolved");
        }
        alert.resolve(Instant.now(clock));
        audit.record(null, "ALERT_RESOLVED", "alert", id);
        return toResponse(alert);
    }

    private Alert findAlert(Long id) {
        return alerts.findById(id).orElseThrow(() -> new NotFoundException("Alert", id));
    }

    private AppUser activeUser(Long id) {
        AppUser user = users.findById(id).orElseThrow(() -> new NotFoundException("User", id));
        if (!user.isActive()) {
            throw new BusinessRuleException("USER_INACTIVE", "The user is not active");
        }
        return user;
    }

    private AlertRuleResponse toResponse(AlertRule r) {
        Device d = r.getDevice();
        return new AlertRuleResponse(r.getId(), r.getName(), r.getMetric(), d == null ? null : d.getId(),
                d == null ? null : d.getName(), r.getOperator(), r.getThreshold(), r.getSeverity(), r.isActive(),
                r.getCreatedBy().getId(), r.getCreatedBy().getName());
    }

    private AlertResponse toResponse(Alert a) {
        AlertRule r = a.getRule();
        AppUser ack = a.getAcknowledgedBy();
        return new AlertResponse(a.getId(), r.getId(), r.getName(), r.getSeverity(), r.getMetric(), r.getOperator(),
                r.getThreshold(), a.getDevice().getId(), a.getDevice().getName(), a.getObservedValue(),
                a.getTriggeredAt(), ack == null ? null : ack.getId(), ack == null ? null : ack.getName(),
                a.getAcknowledgedAt(), a.getResolvedAt());
    }
}
