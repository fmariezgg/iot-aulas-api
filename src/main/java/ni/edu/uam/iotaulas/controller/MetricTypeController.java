package ni.edu.uam.iotaulas.controller;

import ni.edu.uam.iotaulas.dto.MetricTypeResponse;
import ni.edu.uam.iotaulas.repository.MetricTypeRepository;
import org.springframework.data.domain.Sort;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Read-only view of the metric catalog (a handful of rows, so it is not paginated). */
@RestController
@RequestMapping("/api/metric-types")
public class MetricTypeController {

    private final MetricTypeRepository metricTypes;

    public MetricTypeController(MetricTypeRepository metricTypes) {
        this.metricTypes = metricTypes;
    }

    @GetMapping
    @Transactional(readOnly = true)
    public List<MetricTypeResponse> list() {
        return metricTypes.findAll(Sort.by("code")).stream()
                .map(m -> new MetricTypeResponse(m.getCode(), m.getDisplayName(), m.getUnit(),
                        m.getMinValid(), m.getMaxValid()))
                .toList();
    }
}
