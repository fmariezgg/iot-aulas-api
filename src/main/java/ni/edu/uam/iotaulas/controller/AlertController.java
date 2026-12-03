package ni.edu.uam.iotaulas.controller;

import jakarta.validation.Valid;
import ni.edu.uam.iotaulas.dto.AcknowledgeRequest;
import ni.edu.uam.iotaulas.dto.AlertResponse;
import ni.edu.uam.iotaulas.dto.PageResponse;
import ni.edu.uam.iotaulas.service.AlertService;
import ni.edu.uam.iotaulas.service.Pagination;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/alerts")
public class AlertController {

    private final AlertService service;

    public AlertController(AlertService service) {
        this.service = service;
    }

    @GetMapping
    public PageResponse<AlertResponse> list(@RequestParam(required = false) Boolean open,
                                            @RequestParam(required = false) Long deviceId,
                                            @RequestParam(defaultValue = Pagination.DEFAULT_PAGE_PARAM) int page,
                                            @RequestParam(defaultValue = Pagination.DEFAULT_SIZE_PARAM) int size) {
        return service.listAlerts(open, deviceId, page, size);
    }

    @PatchMapping("/{id}/acknowledge")
    public AlertResponse acknowledge(@PathVariable Long id, @Valid @RequestBody AcknowledgeRequest request) {
        return service.acknowledge(id, request.userId());
    }

    @PatchMapping("/{id}/resolve")
    public AlertResponse resolve(@PathVariable Long id) {
        return service.resolve(id);
    }
}
