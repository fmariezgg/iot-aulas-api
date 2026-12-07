package ni.edu.uam.iotaulas.controller;

import jakarta.validation.Valid;
import ni.edu.uam.iotaulas.dto.PageResponse;
import ni.edu.uam.iotaulas.dto.DeviceRequest;
import ni.edu.uam.iotaulas.dto.DeviceResponse;
import ni.edu.uam.iotaulas.dto.DeviceStatusRequest;
import ni.edu.uam.iotaulas.service.Pagination;
import ni.edu.uam.iotaulas.service.DeviceService;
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
@RequestMapping("/api/devices")
public class DeviceController {

    private final DeviceService service;

    public DeviceController(DeviceService service) {
        this.service = service;
    }

    @PostMapping
    public ResponseEntity<DeviceResponse> create(@Valid @RequestBody DeviceRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.create(request));
    }

    @GetMapping
    public PageResponse<DeviceResponse> list(@RequestParam(required = false) Long classroomId,
                                    @RequestParam(defaultValue = Pagination.DEFAULT_PAGE_PARAM) int page,
                                    @RequestParam(defaultValue = Pagination.DEFAULT_SIZE_PARAM) int size) {
        return service.list(classroomId, page, size);
    }

    @PatchMapping("/{id}/status")
    public DeviceResponse changeStatus(@PathVariable Long id, @Valid @RequestBody DeviceStatusRequest request) {
        return service.changeStatus(id, request.status());
    }

    @GetMapping("/{id}")
    public DeviceResponse get(@PathVariable Long id) {
        return service.get(id);
    }
}
