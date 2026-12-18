package kz.kbtu.clinic.service;

import kz.kbtu.clinic.dto.AppointmentDtos.*;
import kz.kbtu.clinic.dto.CatalogDtos.ServiceDto;
import kz.kbtu.clinic.dto.ClientDtos.ClientDto;
import kz.kbtu.clinic.dto.ClinicDtos.BranchDto;
import kz.kbtu.clinic.dto.ClinicDtos.ClinicDto;
import kz.kbtu.clinic.dto.ClinicDtos.UserDto;
import kz.kbtu.clinic.entity.*;
import kz.kbtu.clinic.util.Times;

import java.time.ZoneId;

/** Entity -> DTO conversions in one place. Call inside a transaction (lazy associations). */
public final class Mapper {
    private Mapper() {}

    public static ClinicDto clinic(Clinic c) {
        return new ClinicDto(c.getId(), c.getName(), c.getSlug(), c.getTimezone(), c.getCurrency(),
                c.getOpenTime(), c.getCloseTime(), c.getSlotMinutes(), c.isOnlineBookingEnabled());
    }

    public static UserDto user(User u) {
        return new UserDto(u.getId(), u.getEmail(), u.getFullName(), u.getPhone(), u.getRole(), u.getSpecialty(),
                u.isActive(), u.getCreatedAt());
    }

    public static BranchDto branch(Branch b) {
        return new BranchDto(b.getId(), b.getName(), b.getAddress(), b.getPhone(), b.isActive());
    }

    public static ClientDto client(Client c) {
        return new ClientDto(c.getId(), c.getFullName(), c.getPhone(), c.getEmail(), c.getBirthDate(), c.getSource(),
                c.getNotes(), c.getTags().stream().sorted().toList(), c.getCreatedAt(), c.getUpdatedAt());
    }

    public static ServiceDto service(ClinicService s) {
        ServiceCategory cat = s.getCategory();
        return new ServiceDto(s.getId(), cat == null ? null : cat.getId(), cat == null ? null : cat.getName(),
                s.getName(), s.getDescription(), s.getPrice(), s.getDurationMinutes(), s.isActive(), s.getCreatedAt());
    }

    public static AppointmentDto appointment(Appointment a, ZoneId zone) {
        return new AppointmentDto(a.getId(), a.getStatus(), a.getSource(),
                Times.toLocal(a.getStartsAt(), zone), Times.toLocal(a.getEndsAt(), zone), a.getComment(), a.getPrice(),
                new ClientRef(a.getClient().getId(), a.getClient().getFullName(), a.getClient().getPhone()),
                new DoctorRef(a.getDoctor().getId(), a.getDoctor().getFullName(), a.getDoctor().getSpecialty()),
                new ServiceRef(a.getService().getId(), a.getService().getName(), a.getService().getDurationMinutes()),
                new BranchRef(a.getBranch().getId(), a.getBranch().getName()),
                a.getStatus().allowedNext(), a.getStatus().editable(), a.getCreatedAt());
    }
}
