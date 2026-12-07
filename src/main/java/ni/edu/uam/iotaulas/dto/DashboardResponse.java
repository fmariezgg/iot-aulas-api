package ni.edu.uam.iotaulas.dto;

import ni.edu.uam.iotaulas.model.DeviceStatus;

import java.util.Map;

/** Snapshot for the home panel. staleDevices counts ONLINE devices with no signal for a while. */
public record DashboardResponse(long buildings, long classrooms, long devices,
                                Map<DeviceStatus, Long> devicesByStatus, long staleDevices, long openAlerts,
                                long openMaintenanceRequests, long pendingCommands, long activeUsers) {
}
