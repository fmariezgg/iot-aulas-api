package ni.edu.uam.iotaulas.controller;

import jakarta.validation.Valid;
import ni.edu.uam.iotaulas.dto.CommandCreateRequest;
import ni.edu.uam.iotaulas.dto.CommandResponse;
import ni.edu.uam.iotaulas.dto.CommandStatusRequest;
import ni.edu.uam.iotaulas.dto.PageResponse;
import ni.edu.uam.iotaulas.model.CommandStatus;
import ni.edu.uam.iotaulas.service.CommandService;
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
@RequestMapping("/api/commands")
public class CommandController {

    private final CommandService service;

    public CommandController(CommandService service) {
        this.service = service;
    }

    @PostMapping
    public ResponseEntity<CommandResponse> create(@Valid @RequestBody CommandCreateRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.create(request));
    }

    @GetMapping
    public PageResponse<CommandResponse> list(@RequestParam(required = false) Long deviceId,
                                              @RequestParam(required = false) CommandStatus status,
                                              @RequestParam(defaultValue = Pagination.DEFAULT_PAGE_PARAM) int page,
                                              @RequestParam(defaultValue = Pagination.DEFAULT_SIZE_PARAM) int size) {
        return service.list(deviceId, status, page, size);
    }

    @GetMapping("/{id}")
    public CommandResponse get(@PathVariable Long id) {
        return service.get(id);
    }

    @PatchMapping("/{id}/status")
    public CommandResponse changeStatus(@PathVariable Long id, @Valid @RequestBody CommandStatusRequest request) {
        return service.changeStatus(id, request);
    }
}
