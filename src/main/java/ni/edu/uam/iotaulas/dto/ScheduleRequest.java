package ni.edu.uam.iotaulas.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.DayOfWeek;
import java.time.LocalTime;

public record ScheduleRequest(
        @NotNull(message = "classroomId is required") Long classroomId,
        @NotNull(message = "teacherId is required") Long teacherId,
        @Size(max = 150, message = "courseName must have at most 150 characters") String courseName,
        @NotNull(message = "dayOfWeek is required") DayOfWeek dayOfWeek,
        @NotNull(message = "startTime is required") LocalTime startTime,
        @NotNull(message = "endTime is required") LocalTime endTime
) {
}
