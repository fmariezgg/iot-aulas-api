package ni.edu.uam.iotaulas.controller;

import ni.edu.uam.iotaulas.dto.DashboardResponse;
import ni.edu.uam.iotaulas.dto.LatestReadingResponse;
import ni.edu.uam.iotaulas.service.DashboardService;
import ni.edu.uam.iotaulas.service.LatestReadingService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
public class DashboardController {

    private final DashboardService dashboard;
    private final LatestReadingService latest;

    public DashboardController(DashboardService dashboard, LatestReadingService latest) {
        this.dashboard = dashboard;
        this.latest = latest;
    }

    @GetMapping("/api/dashboard")
    public DashboardResponse dashboard() {
        return dashboard.summary();
    }

    @GetMapping("/api/devices/{id}/latest")
    public List<LatestReadingResponse> latest(@PathVariable Long id) {
        return latest.forDevice(id);
    }
}
