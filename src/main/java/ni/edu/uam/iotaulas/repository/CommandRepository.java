package ni.edu.uam.iotaulas.repository;

import ni.edu.uam.iotaulas.model.Command;
import ni.edu.uam.iotaulas.model.CommandStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;

public interface CommandRepository extends JpaRepository<Command, Long> {

    @Query("select c from Command c where (:deviceId is null or c.device.id = :deviceId) "
            + "and (:status is null or c.status = :status)")
    Page<Command> search(@Param("deviceId") Long deviceId, @Param("status") CommandStatus status, Pageable pageable);

    long countByStatusIn(Collection<CommandStatus> statuses);
}
