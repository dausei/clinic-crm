package kz.kbtu.clinic.dto;

import jakarta.validation.constraints.*;
import kz.kbtu.clinic.entity.AppointmentStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

/** Shapes exposed to anonymous visitors. Deliberately minimal: no ids of staff accounts, no emails, no client data. */
public final class PublicDtos {
    private PublicDtos() {}

    public record PublicBranch(Long id, String name, String address, String phone) {}

    public record PublicClinic(String name, String slug, String timezone, String currency,
                               LocalTime openTime, LocalTime closeTime, boolean onlineBookingEnabled,
                               List<PublicBranch> branches) {}

    public record PublicService(Long id, String name, String description, BigDecimal price, int durationMinutes,
                                Long categoryId, String categoryName) {}

    public record PublicDoctor(Long id, String fullName, String specialty) {}

    public record BookingRequest(
            @NotBlank @Size(max = 150) String fullName,
            @NotBlank @Size(max = 30) String phone,
            @Email @Size(max = 190) String email,
            @NotNull Long serviceId,
            @NotNull Long doctorId,
            Long branchId,
            @NotNull LocalDateTime startsAt,
            @Size(max = 1000) String comment) {}

    public record BookingResponse(Long reference, AppointmentStatus status, LocalDateTime startsAt,
                                  LocalDateTime endsAt, String clinicName, String serviceName, String doctorName) {}
}
