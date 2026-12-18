package kz.kbtu.clinic;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.time.LocalDate;
import java.util.Map;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.junit.jupiter.api.Assertions.*;

/** End-to-end through the real stack: HTTP -> security -> services -> JPA -> PostgreSQL 16 with the Flyway schema. */
@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
class ClinicFlowIT {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> db = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;

    @BeforeAll
    static void relaxRateLimits() {
        System.setProperty("app.rate-limit.signup.max", "1000");
        System.setProperty("app.rate-limit.login.max", "1000");
    }

    record Clinic(String token, String slug) {}

    private JsonNode call(MockHttpServletRequestBuilder req, String token, Object body, int expected) throws Exception {
        if (token != null) req.header("Authorization", "Bearer " + token);
        if (body != null) req.contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body));
        MvcResult r = mvc.perform(req).andExpect(status().is(expected)).andReturn();
        String content = r.getResponse().getContentAsString();
        return content.isBlank() ? null : json.readTree(content);
    }

    private Clinic signup(String name, String email) throws Exception {
        JsonNode r = call(post("/api/auth/signup"), null,
                Map.of("clinicName", name, "fullName", "Owner", "email", email, "password", "Passw0rd1"), 201);
        return new Clinic(r.get("accessToken").asText(), r.get("clinic").get("slug").asText());
    }

    private long create(String path, String token, Object body) throws Exception {
        return call(post(path), token, body, 201).get("id").asLong();
    }

    @Test
    void doctorCannotBeDoubleBooked_andClinicsAreIsolated() throws Exception {
        Clinic a = signup("Clinic A", "a-owner@example.com");
        Clinic b = signup("Clinic B", "b-owner@example.com");

        long doctor = create("/api/staff", a.token(), Map.of("email", "doc@example.com", "password", "Doctor123",
                "fullName", "Dr A", "role", "DOCTOR"));
        long service = create("/api/services", a.token(), Map.of("name", "Peel", "price", 1000, "durationMinutes", 60));
        long client = create("/api/clients", a.token(), Map.of("fullName", "Client", "phone", "+77010000001"));
        long client2 = create("/api/clients", a.token(), Map.of("fullName", "Client Two", "phone", "+77010000002"));
        String day = LocalDate.now().plusDays(3).toString();

        call(post("/api/appointments"), a.token(), Map.of("clientId", client, "doctorId", doctor, "serviceId", service,
                "startsAt", day + "T10:00:00"), 201);
        // overlaps the first one by 30 minutes
        call(post("/api/appointments"), a.token(), Map.of("clientId", client2, "doctorId", doctor, "serviceId", service,
                "startsAt", day + "T10:30:00"), 409);
        // back-to-back is fine
        call(post("/api/appointments"), a.token(), Map.of("clientId", client2, "doctorId", doctor, "serviceId", service,
                "startsAt", day + "T11:00:00"), 201);

        // clinic B sees nothing of clinic A, and cannot touch it
        assertEquals(0, call(get("/api/clients"), b.token(), null, 200).get("totalItems").asInt());
        call(get("/api/clients/" + client), b.token(), null, 404);
        call(delete("/api/clients/" + client), b.token(), null, 404);
        // ...and cannot book clinic A's doctor into its own schedule
        long bClient = create("/api/clients", b.token(), Map.of("fullName", "B Client", "phone", "+77010000003"));
        long bService = create("/api/services", b.token(), Map.of("name", "X", "price", 1, "durationMinutes", 30));
        call(post("/api/appointments"), b.token(), Map.of("clientId", bClient, "doctorId", doctor, "serviceId", bService,
                "startsAt", day + "T15:00:00"), 400);
    }

    @Test
    void guestCanBookOnlyFreeSlots_andRequestWaitsForStaff() throws Exception {
        Clinic c = signup("Guest Clinic", "guest-owner@example.com");
        long doctor = create("/api/staff", c.token(), Map.of("email", "gdoc@example.com", "password", "Doctor123",
                "fullName", "Dr G", "role", "DOCTOR"));
        long service = create("/api/services", c.token(), Map.of("name", "Consult", "price", 500, "durationMinutes", 30));
        String day = LocalDate.now().plusDays(2).toString();
        String base = "/api/public/clinics/" + c.slug();

        JsonNode slots = call(get(base + "/slots").param("doctorId", "" + doctor).param("serviceId", "" + service)
                .param("date", day), null, null, 200);
        assertTrue(slots.size() > 0);

        Map<String, Object> req = Map.of("fullName", "Guest", "phone", "+7 707 000 11 22", "serviceId", service,
                "doctorId", doctor, "startsAt", day + "T12:00:00");
        JsonNode booked = call(post(base + "/booking-requests"), null, req, 201);
        assertEquals("REQUESTED", booked.get("status").asText());
        // same slot again -> conflict
        call(post(base + "/booking-requests"), null, req, 409);
        // guests have no access to staff data
        call(get("/api/clients"), null, null, 401);
        call(get("/api/appointments"), null, null, 401);
    }

    @Test
    void protectedEndpointsRejectBadTokens() throws Exception {
        call(get("/api/auth/me"), "not-a-jwt", null, 401);
        call(get("/api/auth/me"), null, null, 401);
    }
}
