package ni.edu.uam.iotaulas.controller;

import jakarta.validation.Valid;
import ni.edu.uam.iotaulas.dto.PageResponse;
import ni.edu.uam.iotaulas.dto.ScheduleRequest;
import ni.edu.uam.iotaulas.dto.ScheduleResponse;
import ni.edu.uam.iotaulas.service.Pagination;
import ni.edu.uam.iotaulas.service.ScheduleService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/schedules")
public class ScheduleController {

    private final ScheduleService service;

    public ScheduleController(ScheduleService service) {
        this.service = service;
    }

    @PostMapping
    public ResponseEntity<ScheduleResponse> create(@Valid @RequestBody ScheduleRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.create(request));
    }

    @GetMapping
    public PageResponse<ScheduleResponse> list(@RequestParam(required = false) Long classroomId,
                                               @RequestParam(required = false) Long teacherId,
                                               @RequestParam(defaultValue = Pagination.DEFAULT_PAGE_PARAM) int page,
                                               @RequestParam(defaultValue = Pagination.DEFAULT_SIZE_PARAM) int size) {
        return service.list(classroomId, teacherId, page, size);
    }

    @GetMapping("/{id}")
    public ScheduleResponse get(@PathVariable Long id) {
        return service.get(id);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        service.delete(id);
        return ResponseEntity.noContent().build();
    }
}
