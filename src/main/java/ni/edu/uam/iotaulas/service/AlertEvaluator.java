package ni.edu.uam.iotaulas.service;

import ni.edu.uam.iotaulas.model.Alert;
import ni.edu.uam.iotaulas.model.AlertRule;
import ni.edu.uam.iotaulas.model.Device;
import ni.edu.uam.iotaulas.repository.AlertRepository;
import ni.edu.uam.iotaulas.repository.AlertRuleRepository;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;

/**
 * Checks a freshly ingested reading against the active rules and opens an alert for each rule it meets.
 * Runs inside the ingest transaction. A rule that already has an open alert for the same device does not open
 * another one until the first is resolved, so a sensor that stays above the threshold raises one alert.
 */
@Component
public class AlertEvaluator {

    private final AlertRuleRepository rules;
    private final AlertRepository alerts;
    private final AuditService audit;
    private final Clock clock;

    public AlertEvaluator(AlertRuleRepository rules, AlertRepository alerts, AuditService audit, Clock clock) {
        this.rules = rules;
        this.alerts = alerts;
        this.audit = audit;
        this.clock = clock;
    }

    @Transactional
    public void evaluate(Device device, String metric, double value, Instant recordedAt) {
        for (AlertRule rule : rules.findApplicable(metric, device.getId())) {
            if (!matches(rule, value)
                    || alerts.existsByRuleIdAndDeviceIdAndResolvedAtIsNull(rule.getId(), device.getId())) {
                continue;
            }
            Alert alert = alerts.save(new Alert(rule, device, value, Instant.now(clock)));
            audit.record(null, "ALERT_TRIGGERED", "alert", alert.getId(),
                    "rule", rule.getName(), "deviceId", device.getId().toString());
        }
    }

    static boolean matches(AlertRule rule, double value) {
        return switch (rule.getOperator()) {
            case GT -> value > rule.getThreshold();
            case GTE -> value >= rule.getThreshold();
            case LT -> value < rule.getThreshold();
            case LTE -> value <= rule.getThreshold();
        };
    }
}
