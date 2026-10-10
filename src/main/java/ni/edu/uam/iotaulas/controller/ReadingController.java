package ni.edu.uam.iotaulas.controller;

import jakarta.validation.Valid;
import ni.edu.uam.iotaulas.dto.ReadingRequest;
import ni.edu.uam.iotaulas.dto.ReadingResponse;
import ni.edu.uam.iotaulas.service.ReadingService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/devices/{deviceId}/readings")
public class ReadingController {

    private final ReadingService service;

    public ReadingController(ReadingService service) {
        this.service = service;
    }

    @PostMapping
    public ResponseEntity<ReadingResponse> create(@PathVariable Long deviceId,
                                                  @Valid @RequestBody ReadingRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.create(deviceId, request));
    }

    @GetMapping
    public List<ReadingResponse> list(@PathVariable Long deviceId) {
        return service.listByDevice(deviceId);
    }
}
