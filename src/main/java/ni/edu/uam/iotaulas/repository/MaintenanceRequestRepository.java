package ni.edu.uam.iotaulas.repository;

import ni.edu.uam.iotaulas.model.MaintenanceRequest;
import ni.edu.uam.iotaulas.model.RequestStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;

public interface MaintenanceRequestRepository extends JpaRepository<MaintenanceRequest, Long> {

    @Query("select m from MaintenanceRequest m where (:status is null or m.status = :status) "
            + "and (:assignedTo is null or m.assignedTo.id = :assignedTo) "
            + "and (:classroomId is null or m.classroom.id = :classroomId)")
    Page<MaintenanceRequest> search(@Param("status") RequestStatus status, @Param("assignedTo") Long assignedTo,
                                    @Param("classroomId") Long classroomId, Pageable pageable);

    long countByStatusIn(Collection<RequestStatus> statuses);
}
