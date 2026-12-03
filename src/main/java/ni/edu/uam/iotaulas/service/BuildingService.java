package ni.edu.uam.iotaulas.service;

import ni.edu.uam.iotaulas.dto.BuildingRequest;
import ni.edu.uam.iotaulas.dto.BuildingResponse;
import ni.edu.uam.iotaulas.exception.NotFoundException;
import ni.edu.uam.iotaulas.model.Building;
import ni.edu.uam.iotaulas.repository.BuildingRepository;
import ni.edu.uam.iotaulas.dto.PageResponse;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;


@Service
@Transactional(readOnly = true)
public class BuildingService {

    private final BuildingRepository repository;

    public BuildingService(BuildingRepository repository) {
        this.repository = repository;
    }

    @Transactional
    public BuildingResponse create(BuildingRequest request) {
        Building saved = repository.save(new Building(request.name(), request.address()));
        return toResponse(saved);
    }

    public PageResponse<BuildingResponse> list(int page, int size) {
        return PageResponse.from(
                repository.findAll(Pagination.of(page, size, Sort.by("id"))), this::toResponse);
    }

    public BuildingResponse get(Long id) {
        return toResponse(repository.findById(id).orElseThrow(() -> new NotFoundException("Building", id)));
    }

    private BuildingResponse toResponse(Building b) {
        return new BuildingResponse(b.getId(), b.getName(), b.getAddress(), b.getCreatedAt());
    }
}
