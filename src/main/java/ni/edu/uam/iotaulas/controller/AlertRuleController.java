package ni.edu.uam.iotaulas.controller;

import jakarta.validation.Valid;
import ni.edu.uam.iotaulas.dto.ActiveRequest;
import ni.edu.uam.iotaulas.dto.AlertRuleRequest;
import ni.edu.uam.iotaulas.dto.AlertRuleResponse;
import ni.edu.uam.iotaulas.dto.PageResponse;
import ni.edu.uam.iotaulas.service.AlertService;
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
@RequestMapping("/api/alert-rules")
public class AlertRuleController {

    private final AlertService service;

    public AlertRuleController(AlertService service) {
        this.service = service;
    }

    @PostMapping
    public ResponseEntity<AlertRuleResponse> create(@Valid @RequestBody AlertRuleRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.createRule(request));
    }

    @GetMapping
    public PageResponse<AlertRuleResponse> list(@RequestParam(defaultValue = Pagination.DEFAULT_PAGE_PARAM) int page,
                                                @RequestParam(defaultValue = Pagination.DEFAULT_SIZE_PARAM) int size) {
        return service.listRules(page, size);
    }

    @PatchMapping("/{id}/active")
    public AlertRuleResponse setActive(@PathVariable Long id, @Valid @RequestBody ActiveRequest request) {
        return service.setRuleActive(id, request.active());
    }
}
