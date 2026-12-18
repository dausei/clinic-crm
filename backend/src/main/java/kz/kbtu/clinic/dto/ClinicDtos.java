package kz.kbtu.clinic.dto;

import jakarta.validation.constraints.*;
import kz.kbtu.clinic.entity.Role;

import java.time.Instant;
import java.time.LocalTime;

public final class ClinicDtos {
    private ClinicDtos() {}

    public record ClinicDto(Long id, String name, String slug, String timezone, String currency,
                            LocalTime openTime, LocalTime closeTime, int slotMinutes, boolean onlineBookingEnabled) {}

    public record ClinicUpdateRequest(
            @NotBlank @Size(max = 150) String name,
            @NotBlank String timezone,
            @NotBlank @Pattern(regexp = "^[A-Z]{3}$", message = "must be a 3-letter ISO currency code") String currency,
            @NotNull LocalTime openTime,
            @NotNull LocalTime closeTime,
            @NotNull @Min(5) @Max(240) Integer slotMinutes,
            @NotNull Boolean onlineBookingEnabled) {}

    public record BranchDto(Long id, String name, String address, String phone, boolean active) {}

    public record BranchRequest(
            @NotBlank @Size(max = 120) String name,
            @Size(max = 255) String address,
            @Size(max = 30) String phone,
            Boolean active) {}

    public record UserDto(Long id, String email, String fullName, String phone, Role role, String specialty,
                          boolean active, Instant createdAt) {}

    public record StaffCreateRequest(
            @NotBlank @Email @Size(max = 190) String email,
            @NotBlank @Size(min = 8, max = 64) String password,
            @NotBlank @Size(max = 150) String fullName,
            @Size(max = 30) String phone,
            @NotNull Role role,
            @Size(max = 120) String specialty) {}

    /** password is optional: when present the owner resets the employee's password. */
    public record StaffUpdateRequest(
            @NotBlank @Size(max = 150) String fullName,
            @Size(max = 30) String phone,
            @NotNull Role role,
            @Size(max = 120) String specialty,
            @NotNull Boolean active,
            @Size(min = 8, max = 64) String password) {}
}
