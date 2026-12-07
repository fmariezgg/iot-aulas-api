package ni.edu.uam.iotaulas.dto;

import java.time.DayOfWeek;
import java.time.LocalTime;

public record ScheduleResponse(Long id, Long classroomId, String classroomCode, Long teacherId, String teacherName,
                               String courseName, DayOfWeek dayOfWeek, LocalTime startTime, LocalTime endTime) {
}
