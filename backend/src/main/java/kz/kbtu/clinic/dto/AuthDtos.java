package kz.kbtu.clinic.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public final class AuthDtos {
    private AuthDtos() {}

    public record SignupRequest(
            @NotBlank @Size(max = 150) String clinicName,
            @NotBlank @Size(max = 150) String fullName,
            @NotBlank @Email @Size(max = 190) String email,
            @NotBlank @Size(min = 8, max = 64) String password,
            @Size(max = 30) String phone) {}

    public record LoginRequest(
            @NotBlank @Email String email,
            @NotBlank String password) {}

    public record RefreshRequest(@NotBlank String refreshToken) {}

    public record ChangePasswordRequest(
            @NotBlank String currentPassword,
            @NotBlank @Size(min = 8, max = 64) String newPassword) {}

    public record UpdateProfileRequest(
            @NotBlank @Size(max = 150) String fullName,
            @Size(max = 30) String phone) {}

    public record MeResponse(ClinicDtos.UserDto user, ClinicDtos.ClinicDto clinic) {}

    public record AuthResponse(String accessToken, String refreshToken, long expiresIn, String tokenType,
                               ClinicDtos.UserDto user, ClinicDtos.ClinicDto clinic) {}
}
