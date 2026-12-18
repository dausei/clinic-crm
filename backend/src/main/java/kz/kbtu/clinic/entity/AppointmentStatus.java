package kz.kbtu.clinic.entity;

import java.util.EnumSet;
import java.util.Set;

public enum AppointmentStatus {
    /** Online request from the public page, waiting for staff confirmation. */
    REQUESTED,
    CONFIRMED,
    ARRIVED,
    COMPLETED,
    CANCELLED,
    NO_SHOW;

    /** Statuses that occupy the doctor's time. Must match the exclusion constraint in V1__init.sql. */
    public static final Set<AppointmentStatus> OCCUPYING = EnumSet.of(REQUESTED, CONFIRMED, ARRIVED, COMPLETED);

    public boolean occupiesTime() { return OCCUPYING.contains(this); }

    /** Only these statuses allow editing time, doctor, service. */
    public boolean editable() { return this == REQUESTED || this == CONFIRMED; }

    public Set<AppointmentStatus> allowedNext() {
        return switch (this) {
            case REQUESTED -> EnumSet.of(CONFIRMED, CANCELLED);
            case CONFIRMED -> EnumSet.of(ARRIVED, CANCELLED, NO_SHOW);
            case ARRIVED -> EnumSet.of(COMPLETED, CANCELLED);
            case COMPLETED, CANCELLED, NO_SHOW -> EnumSet.noneOf(AppointmentStatus.class);
        };
    }

    public boolean canMoveTo(AppointmentStatus next) { return allowedNext().contains(next); }
}
