package ni.edu.uam.iotaulas.service;

import ni.edu.uam.iotaulas.dto.PageResponse;
import ni.edu.uam.iotaulas.dto.ReadingRequest;
import ni.edu.uam.iotaulas.dto.ReadingResponse;
import ni.edu.uam.iotaulas.exception.InvalidReadingException;
import ni.edu.uam.iotaulas.exception.NotFoundException;
import ni.edu.uam.iotaulas.model.Device;
import ni.edu.uam.iotaulas.model.MetricType;
import ni.edu.uam.iotaulas.model.Reading;
import ni.edu.uam.iotaulas.repository.DeviceRepository;
import ni.edu.uam.iotaulas.repository.MetricTypeRepository;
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
    private final MetricTypeRepository metricTypes;
    private final AlertEvaluator alertEvaluator;

    public ReadingService(ReadingRepository readings, DeviceRepository devices, MetricTypeRepository metricTypes,
                          AlertEvaluator alertEvaluator) {
        this.readings = readings;
        this.devices = devices;
        this.metricTypes = metricTypes;
        this.alertEvaluator = alertEvaluator;
    }

    @Transactional
    public ReadingResponse create(Long deviceId, ReadingRequest request) {
        Device device = findDevice(deviceId);
        String metric = request.metric().trim();
        validateAgainstCatalog(metric, request.value());
        Instant receivedAt = Instant.now();
        Instant recordedAt = request.recordedAt() != null ? request.recordedAt() : receivedAt;
        Reading saved = readings.save(
                new Reading(device, metric, request.value(), request.unit(), recordedAt));
        // Same transaction as the insert: the raw row and the derived "latest" row commit or roll back together.
        readings.upsertLatest(deviceId, metric, request.value(), request.unit(), recordedAt);
        // last_seen_at tracks when the server last heard from the device, so it uses the receive time, not
        // recorded_at (which can be old for buffered readings or wrong/future for a bad device clock).
        // Device.status is deliberately untouched here.
        devices.touchLastSeen(deviceId, receivedAt);
        // Same transaction: the reading and any alert it triggers are stored together.
        alertEvaluator.evaluate(device, metric, request.value(), recordedAt);
        return toResponse(saved);
    }

    public PageResponse<ReadingResponse> listByDevice(Long deviceId, int page, int size) {
        findDevice(deviceId);
        // Newest first; the ordering lives in the repository method name.
        return PageResponse.from(
                readings.findByDeviceIdOrderByRecordedAtDescIdDesc(deviceId, Pagination.of(page, size, Sort.unsorted())),
                this::toResponse);
    }

    // Strict exact match on the trimmed code: no case folding or aliases.
    private void validateAgainstCatalog(String metric, double value) {
        MetricType type = metricTypes.findById(metric)
                .orElseThrow(() -> new InvalidReadingException("Unknown metric '" + metric + "'"));
        boolean belowMin = type.getMinValid() != null && value < type.getMinValid();
        boolean aboveMax = type.getMaxValid() != null && value > type.getMaxValid();
        if (belowMin || aboveMax) {
            throw new InvalidReadingException("Value " + value + " is out of range for metric '" + metric + "'");
        }
    }

    private Device findDevice(Long deviceId) {
        return devices.findById(deviceId).orElseThrow(() -> new NotFoundException("Device", deviceId));
    }

    private ReadingResponse toResponse(Reading r) {
        return new ReadingResponse(r.getId(), r.getDevice().getId(), r.getMetric(), r.getValue(),
                r.getUnit(), r.getRecordedAt());
    }
}
