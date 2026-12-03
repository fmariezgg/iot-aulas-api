package ni.edu.uam.iotaulas.maintenance;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(TelemetryMaintenanceProperties.class)
class MaintenanceConfig {

    // Injected so tests (and callers of the service) control "now".
    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }
}
