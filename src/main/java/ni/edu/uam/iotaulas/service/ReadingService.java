package ni.edu.uam.iotaulas.service;

import ni.edu.uam.iotaulas.dto.PageResponse;
import ni.edu.uam.iotaulas.dto.ReadingRequest;
import ni.edu.uam.iotaulas.dto.ReadingResponse;
import ni.edu.uam.iotaulas.exception.NotFoundException;
import ni.edu.uam.iotaulas.model.Device;
import ni.edu.uam.iotaulas.model.Reading;
import ni.edu.uam.iotaulas.repository.DeviceRepository;
import ni.edu.uam.iotaulas.repository.ReadingRepository;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

@Service
@Transactional(readOnly = true)
public class ReadingService {

    private final ReadingRepository readings;
    private final DeviceRepository devices;

    public ReadingService(ReadingRepository readings, DeviceRepository devices) {
        this.readings = readings;
        this.devices = devices;
    }

    @Transactional
    public ReadingResponse create(Long deviceId, ReadingRequest request) {
        Device device = findDevice(deviceId);
        Instant recordedAt = request.recordedAt() != null ? request.recordedAt() : Instant.now();
        Reading saved = readings.save(
                new Reading(device, request.metric(), request.value(), request.unit(), recordedAt));
        return toResponse(saved);
    }

    public PageResponse<ReadingResponse> listByDevice(Long deviceId, int page, int size) {
        findDevice(deviceId);
        // Newest first; the ordering lives in the repository method name.
        return PageResponse.from(
                readings.findByDeviceIdOrderByRecordedAtDescIdDesc(deviceId, Pagination.of(page, size, Sort.unsorted())),
                this::toResponse);
    }

    private Device findDevice(Long deviceId) {
        return devices.findById(deviceId).orElseThrow(() -> new NotFoundException("Device", deviceId));
    }

    private ReadingResponse toResponse(Reading r) {
        return new ReadingResponse(r.getId(), r.getDevice().getId(), r.getMetric(), r.getValue(),
                r.getUnit(), r.getRecordedAt());
    }
}
