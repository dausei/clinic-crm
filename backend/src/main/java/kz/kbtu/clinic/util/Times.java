package kz.kbtu.clinic.util;

import java.time.*;

/** The API speaks clinic-local time (LocalDateTime); the database stores instants (timestamptz). */
public final class Times {
    private Times() {}

    public static LocalDateTime toLocal(Instant i, ZoneId zone) {
        return i == null ? null : LocalDateTime.ofInstant(i, zone);
    }

    public static Instant toInstant(LocalDateTime t, ZoneId zone) {
        return t.atZone(zone).toInstant();
    }

    public static Instant startOfDay(LocalDate d, ZoneId zone) {
        return d.atStartOfDay(zone).toInstant();
    }

    /** Exclusive end of the given calendar day. */
    public static Instant endOfDay(LocalDate d, ZoneId zone) {
        return d.plusDays(1).atStartOfDay(zone).toInstant();
    }
}
