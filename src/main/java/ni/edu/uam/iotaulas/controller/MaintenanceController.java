package ni.edu.uam.iotaulas.controller;

import jakarta.validation.Valid;
import ni.edu.uam.iotaulas.dto.AssignRequest;
import ni.edu.uam.iotaulas.dto.MaintenanceCreateRequest;
import ni.edu.uam.iotaulas.dto.MaintenanceResponse;
import ni.edu.uam.iotaulas.dto.MaintenanceStatusRequest;
import ni.edu.uam.iotaulas.dto.PageResponse;
import ni.edu.uam.iotaulas.model.RequestStatus;
import ni.edu.uam.iotaulas.service.MaintenanceService;
import ni.edu.uam.iotaulas.service.Pagination;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/maintenance-requests")
public class MaintenanceController {

    private final MaintenanceService service;

    public MaintenanceController(MaintenanceService service) {
        this.service = service;
    }

    @PostMapping
    public ResponseEntity<MaintenanceResponse> create(@Valid @RequestBody MaintenanceCreateRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.create(request));
    }

    @GetMapping
    public PageResponse<MaintenanceResponse> list(@RequestParam(required = false) RequestStatus status,
                                                  @RequestParam(required = false) Long assignedTo,
                                                  @RequestParam(required = false) Long classroomId,
                                                  @RequestParam(defaultValue = Pagination.DEFAULT_PAGE_PARAM) int page,
                                                  @RequestParam(defaultValue = Pagination.DEFAULT_SIZE_PARAM) int size) {
        return service.list(status, assignedTo, classroomId, page, size);
    }

    @GetMapping("/{id}")
    public MaintenanceResponse get(@PathVariable Long id) {
        return service.get(id);
    }

    @PatchMapping("/{id}/status")
    public MaintenanceResponse changeStatus(@PathVariable Long id,
                                            @Valid @RequestBody MaintenanceStatusRequest request) {
        return service.changeStatus(id, request.status());
    }

    @PatchMapping("/{id}/assign")
    public MaintenanceResponse assign(@PathVariable Long id, @Valid @RequestBody AssignRequest request) {
        return service.assign(id, request);
    }
}
