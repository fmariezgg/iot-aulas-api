package ni.edu.uam.iotaulas.repository;

import ni.edu.uam.iotaulas.model.Reading;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ReadingRepository extends JpaRepository<Reading, Long> {

    Page<Reading> findByDeviceIdOrderByRecordedAtDescIdDesc(Long deviceId, Pageable pageable);
}
