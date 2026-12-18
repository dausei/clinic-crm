package kz.kbtu.clinic.dto;

import java.time.Instant;
import java.util.List;
import java.util.Map;

public final class MiscDtos {
    private MiscDtos() {}

    public record DashboardDto(long todayTotal, Map<String, Long> todayByStatus, long pendingRequests,
                               long totalClients, long newClientsThisMonth,
                               List<AppointmentDtos.AppointmentDto> nextAppointments) {}

    public record AuditDto(Long id, Long userId, String actor, String action, String entityType, Long entityId,
                           String details, Instant createdAt) {}
}
