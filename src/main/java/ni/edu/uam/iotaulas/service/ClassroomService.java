package ni.edu.uam.iotaulas.service;

import ni.edu.uam.iotaulas.dto.ClassroomRequest;
import ni.edu.uam.iotaulas.dto.ClassroomResponse;
import ni.edu.uam.iotaulas.exception.NotFoundException;
import ni.edu.uam.iotaulas.model.Building;
import ni.edu.uam.iotaulas.model.Classroom;
import ni.edu.uam.iotaulas.repository.BuildingRepository;
import ni.edu.uam.iotaulas.repository.ClassroomRepository;
import ni.edu.uam.iotaulas.dto.PageResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;


@Service
@Transactional(readOnly = true)
public class ClassroomService {

    private final ClassroomRepository classrooms;
    private final BuildingRepository buildings;

    public ClassroomService(ClassroomRepository classrooms, BuildingRepository buildings) {
        this.classrooms = classrooms;
        this.buildings = buildings;
    }

    @Transactional
    public ClassroomResponse create(ClassroomRequest request) {
        Building building = buildings.findById(request.buildingId())
                .orElseThrow(() -> new NotFoundException("Building", request.buildingId()));
        Classroom saved = classrooms.save(
                new Classroom(building, request.code(), request.floor(), request.capacity()));
        return toResponse(saved);
    }

    public PageResponse<ClassroomResponse> list(Long buildingId, int page, int size) {
        Pageable pageable = Pagination.of(page, size, Sort.by("id"));
        Page<Classroom> found = buildingId == null
                ? classrooms.findAll(pageable)
                : classrooms.findByBuildingId(buildingId, pageable);
        return PageResponse.from(found, this::toResponse);
    }

    public ClassroomResponse get(Long id) {
        return toResponse(classrooms.findById(id).orElseThrow(() -> new NotFoundException("Classroom", id)));
    }

    private ClassroomResponse toResponse(Classroom c) {
        return new ClassroomResponse(c.getId(), c.getBuilding().getId(), c.getCode(), c.getFloor(), c.getCapacity(), c.isActive());
    }
}
