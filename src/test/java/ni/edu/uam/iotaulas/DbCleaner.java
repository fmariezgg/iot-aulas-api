package ni.edu.uam.iotaulas;

import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Empties every table except the Flyway-seeded metric_type catalog, children first. The Spring context
 * (and its PostgreSQL container) is shared by all integration tests, so each one starts from a clean slate.
 */
final class DbCleaner {

    private DbCleaner() {
    }

    static void clean(JdbcTemplate jdbc) {
        for (String table : new String[] {"alert", "alert_rule", "audit_log", "command", "maintenance_request",
                "schedule", "reading_hourly", "reading_latest", "reading", "device", "classroom", "building",
                "app_user"}) {
            jdbc.update("DELETE FROM " + table);
        }
    }
}
