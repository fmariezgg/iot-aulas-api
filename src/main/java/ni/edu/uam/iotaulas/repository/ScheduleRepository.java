package ni.edu.uam.iotaulas.repository;

import ni.edu.uam.iotaulas.model.Schedule;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ScheduleRepository extends JpaRepository<Schedule, Long> {

    @Query("select s from Schedule s where (:classroomId is null or s.classroom.id = :classroomId) "
            + "and (:teacherId is null or s.teacher.id = :teacherId)")
    Page<Schedule> search(@Param("classroomId") Long classroomId, @Param("teacherId") Long teacherId,
                          Pageable pageable);
}
