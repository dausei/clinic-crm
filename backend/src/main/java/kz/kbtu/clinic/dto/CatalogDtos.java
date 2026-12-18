package kz.kbtu.clinic.dto;

import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.time.Instant;

public final class CatalogDtos {
    private CatalogDtos() {}

    public record CategoryRequest(
            @NotBlank @Size(max = 120) String name,
            @Min(0) @Max(10000) Integer sortOrder) {}

    public record CategoryDto(Long id, String name, int sortOrder) {}

    public record ServiceRequest(
            Long categoryId,
            @NotBlank @Size(max = 150) String name,
            @Size(max = 4000) String description,
            @NotNull @DecimalMin("0.00") @Digits(integer = 10, fraction = 2) BigDecimal price,
            @NotNull @Min(5) @Max(600) Integer durationMinutes,
            Boolean active) {}

    public record ServiceDto(Long id, Long categoryId, String categoryName, String name, String description,
                             BigDecimal price, int durationMinutes, boolean active, Instant createdAt) {}
}
