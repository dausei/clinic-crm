package kz.kbtu.clinic;

import kz.kbtu.clinic.entity.AppointmentStatus;
import org.junit.jupiter.api.Test;

import static kz.kbtu.clinic.entity.AppointmentStatus.*;
import static org.junit.jupiter.api.Assertions.*;

class AppointmentStatusTest {

    @Test
    void happyPathIsAllowed() {
        assertTrue(REQUESTED.canMoveTo(CONFIRMED));
        assertTrue(CONFIRMED.canMoveTo(ARRIVED));
        assertTrue(ARRIVED.canMoveTo(COMPLETED));
    }

    @Test
    void cannotSkipSteps() {
        assertFalse(CONFIRMED.canMoveTo(COMPLETED));
        assertFalse(REQUESTED.canMoveTo(ARRIVED));
    }

    @Test
    void finalStatusesAreTerminal() {
        for (AppointmentStatus s : new AppointmentStatus[]{COMPLETED, CANCELLED, NO_SHOW}) {
            assertTrue(s.allowedNext().isEmpty(), s + " must not allow further transitions");
            assertFalse(s.editable());
        }
    }

    @Test
    void onlyCancelledAndNoShowFreeTheSlot() {
        assertFalse(CANCELLED.occupiesTime());
        assertFalse(NO_SHOW.occupiesTime());
        assertTrue(REQUESTED.occupiesTime());
        assertTrue(COMPLETED.occupiesTime());
    }
}
