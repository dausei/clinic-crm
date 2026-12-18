package kz.kbtu.clinic.dto;

import jakarta.validation.constraints.*;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public final class ClientDtos {
    private ClientDtos() {}

    public record ClientRequest(
            @NotBlank @Size(max = 150) String fullName,
            @NotBlank @Size(max = 30) String phone,
            @Email @Size(max = 190) String email,
            @Past LocalDate birthDate,
            @Size(max = 50) String source,
            @Size(max = 4000) String notes,
            @Size(max = 20) List<@NotBlank @Size(max = 40) String> tags) {}

    public record ClientDto(Long id, String fullName, String phone, String email, LocalDate birthDate,
                            String source, String notes, List<String> tags, Instant createdAt, Instant updatedAt) {}

    public record ClientStats(long visitsCount, LocalDateTime lastVisitAt, LocalDateTime nextVisitAt) {}

    public record ClientDetailDto(ClientDto client, ClientStats stats) {}
}
