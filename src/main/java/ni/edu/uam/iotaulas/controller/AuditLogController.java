package ni.edu.uam.iotaulas.controller;

import ni.edu.uam.iotaulas.dto.AuditLogResponse;
import ni.edu.uam.iotaulas.dto.PageResponse;
import ni.edu.uam.iotaulas.service.AuditService;
import ni.edu.uam.iotaulas.service.Pagination;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/audit-log")
public class AuditLogController {

    private final AuditService audit;

    public AuditLogController(AuditService audit) {
        this.audit = audit;
    }

    @GetMapping
    public PageResponse<AuditLogResponse> list(@RequestParam(required = false) String entityType,
                                               @RequestParam(defaultValue = Pagination.DEFAULT_PAGE_PARAM) int page,
                                               @RequestParam(defaultValue = Pagination.DEFAULT_SIZE_PARAM) int size) {
        return audit.list(entityType, page, size);
    }
}
