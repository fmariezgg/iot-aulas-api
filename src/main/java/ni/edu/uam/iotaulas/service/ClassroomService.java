package ni.edu.uam.iotaulas.service;

import ni.edu.uam.iotaulas.dto.ClassroomRequest;
import ni.edu.uam.iotaulas.dto.ClassroomResponse;
import ni.edu.uam.iotaulas.exception.NotFoundException;
import ni.edu.uam.iotaulas.model.Building;
import ni.edu.uam.iotaulas.model.Classroom;
import ni.edu.uam.iotaulas.repository.BuildingRepository;
import ni.edu.uam.iotaulas.repository.ClassroomRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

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

    public List<ClassroomResponse> list(Long buildingId) {
        List<Classroom> found = buildingId == null
                ? classrooms.findAll()
                : classrooms.findByBuildingId(buildingId, org.springframework.data.domain.Pageable.unpaged()).getContent();
        return found.stream().map(this::toResponse).toList();
    }

    public ClassroomResponse get(Long id) {
        return toResponse(classrooms.findById(id).orElseThrow(() -> new NotFoundException("Classroom", id)));
    }

    private ClassroomResponse toResponse(Classroom c) {
        return new ClassroomResponse(c.getId(), c.getBuilding().getId(), c.getCode(), c.getFloor(), c.getCapacity());
    }
}
