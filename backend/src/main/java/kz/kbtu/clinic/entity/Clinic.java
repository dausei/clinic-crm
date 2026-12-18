package kz.kbtu.clinic.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;

/** The tenant. Everything else in the system belongs to exactly one clinic. */
@Entity
@Table(name = "clinics")
@Getter @Setter @NoArgsConstructor
public class Clinic {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String name;
    private String slug;
    private String timezone = "Asia/Almaty";
    private String currency = "KZT";
    private LocalTime openTime = LocalTime.of(9, 0);
    private LocalTime closeTime = LocalTime.of(20, 0);
    private int slotMinutes = 30;
    private boolean onlineBookingEnabled = true;
    private Instant createdAt = Instant.now();

    public ZoneId zone() { return ZoneId.of(timezone); }
}
