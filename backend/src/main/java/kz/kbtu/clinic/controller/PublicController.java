package kz.kbtu.clinic.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import kz.kbtu.clinic.dto.AppointmentDtos.SlotDto;
import kz.kbtu.clinic.dto.PublicDtos.*;
import kz.kbtu.clinic.service.PublicBookingService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

/** No authentication: this is what a guest of the clinic's website sees. */
@RestController
@RequestMapping("/api/public/clinics/{slug}")
@Tag(name = "Public (guest)")
public class PublicController {

    private final PublicBookingService publicBooking;

    public PublicController(PublicBookingService publicBooking) {
        this.publicBooking = publicBooking;
    }

    @Operation(summary = "Clinic card: name, hours, branches")
    @GetMapping
    public PublicClinic clinic(@PathVariable String slug) {
        return publicBooking.clinic(slug);
    }

    @Operation(summary = "Active services (price list)")
    @GetMapping("/services")
    public List<PublicService> services(@PathVariable String slug,
                                        @RequestParam(required = false) Long categoryId,
                                        @RequestParam(required = false) String q) {
        return publicBooking.services(slug, categoryId, q);
    }

    @Operation(summary = "Doctors who accept online bookings")
    @GetMapping("/doctors")
    public List<PublicDoctor> doctors(@PathVariable String slug) {
        return publicBooking.doctors(slug);
    }

    @Operation(summary = "Free slots of a doctor for a service on a date")
    @GetMapping("/slots")
    public List<SlotDto> slots(@PathVariable String slug, @RequestParam Long doctorId, @RequestParam Long serviceId,
                               @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return publicBooking.slots(slug, doctorId, serviceId, date);
    }

    @Operation(summary = "Request an appointment. It is created as REQUESTED until staff confirm it. Rate limited per IP.")
    @PostMapping("/booking-requests")
    @ResponseStatus(HttpStatus.CREATED)
    public BookingResponse request(@PathVariable String slug, @Valid @RequestBody BookingRequest req) {
        return publicBooking.request(slug, req);
    }
}
