package kz.kbtu.clinic.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;

/** A service the clinic sells (e.g. "Chemical peel"). Table name is "services". */
@Entity
@Table(name = "services")
@Getter @Setter @NoArgsConstructor
public class ClinicService {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private Long clinicId;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "category_id")
    private ServiceCategory category;
    private String name;
    private String description;
    private BigDecimal price;
    private int durationMinutes;
    private boolean active = true;
    private Instant createdAt = Instant.now();
}
