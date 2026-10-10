package ni.edu.uam.iotaulas.repository;

import ni.edu.uam.iotaulas.model.Classroom;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ClassroomRepository extends JpaRepository<Classroom, Long> {

    Page<Classroom> findByBuildingId(Long buildingId, Pageable pageable);
}
