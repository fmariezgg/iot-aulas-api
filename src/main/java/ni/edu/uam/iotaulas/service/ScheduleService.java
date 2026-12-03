package ni.edu.uam.iotaulas.service;

import ni.edu.uam.iotaulas.dto.PageResponse;
import ni.edu.uam.iotaulas.dto.ScheduleRequest;
import ni.edu.uam.iotaulas.dto.ScheduleResponse;
import ni.edu.uam.iotaulas.exception.BusinessRuleException;
import ni.edu.uam.iotaulas.exception.NotFoundException;
import ni.edu.uam.iotaulas.model.AppUser;
import ni.edu.uam.iotaulas.model.Classroom;
import ni.edu.uam.iotaulas.model.Role;
import ni.edu.uam.iotaulas.model.Schedule;
import ni.edu.uam.iotaulas.repository.AppUserRepository;
import ni.edu.uam.iotaulas.repository.ClassroomRepository;
import ni.edu.uam.iotaulas.repository.ScheduleRepository;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class ScheduleService {

    private final ScheduleRepository schedules;
    private final ClassroomRepository classrooms;
    private final AppUserRepository users;
    private final AuditService audit;

    public ScheduleService(ScheduleRepository schedules, ClassroomRepository classrooms, AppUserRepository users,
                           AuditService audit) {
        this.schedules = schedules;
        this.classrooms = classrooms;
        this.users = users;
        this.audit = audit;
    }

    @Transactional
    public ScheduleResponse create(ScheduleRequest request) {
        Classroom classroom = classrooms.findById(request.classroomId())
                .orElseThrow(() -> new NotFoundException("Classroom", request.classroomId()));
        AppUser teacher = users.findById(request.teacherId())
                .orElseThrow(() -> new NotFoundException("User", request.teacherId()));
        if (teacher.getRole() != Role.TEACHER || !teacher.isActive()) {
            throw new BusinessRuleException("TEACHER_REQUIRED",
                    "The teacher must be an active user with the TEACHER role");
        }
        if (!request.endTime().isAfter(request.startTime())) {
            throw new BusinessRuleException("INVALID_TIME_RANGE", "endTime must be after startTime");
        }
        // Overlapping blocks are rejected by the ex_schedule_no_overlap constraint (409). saveAndFlush makes the
        // violation surface here instead of at commit.
        Schedule saved = schedules.saveAndFlush(new Schedule(classroom, teacher, blankToNull(request.courseName()),
                request.dayOfWeek(), request.startTime(), request.endTime()));
        audit.record(null, "SCHEDULE_CREATED", "schedule", saved.getId(), "classroomId", classroom.getId().toString());
        return toResponse(saved);
    }

    public PageResponse<ScheduleResponse> list(Long classroomId, Long teacherId, int page, int size) {
        return PageResponse.from(
                schedules.search(classroomId, teacherId, Pagination.of(page, size, Sort.by("id"))),
                this::toResponse);
    }

    public ScheduleResponse get(Long id) {
        return toResponse(find(id));
    }

    @Transactional
    public void delete(Long id) {
        schedules.delete(find(id));
        audit.record(null, "SCHEDULE_DELETED", "schedule", id);
    }

    private Schedule find(Long id) {
        return schedules.findById(id).orElseThrow(() -> new NotFoundException("Schedule", id));
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private ScheduleResponse toResponse(Schedule s) {
        return new ScheduleResponse(s.getId(), s.getClassroom().getId(), s.getClassroom().getCode(),
                s.getTeacher().getId(), s.getTeacher().getName(), s.getCourseName(), s.getDayOfWeek(),
                s.getStartTime(), s.getEndTime());
    }
}
