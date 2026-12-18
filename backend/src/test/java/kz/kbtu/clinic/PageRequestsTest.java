package kz.kbtu.clinic;

import kz.kbtu.clinic.exception.ApiException;
import kz.kbtu.clinic.util.PageRequests;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class PageRequestsTest {

    private static final Map<String, String> ALLOWED = Map.of("name", "fullName");
    private static final Sort DEFAULT = Sort.by("id");

    @Test
    void pageIsOneBasedInTheApi() {
        Pageable p = PageRequests.of(1, 10, null, ALLOWED, DEFAULT);
        assertEquals(0, p.getPageNumber());
        assertEquals(10, p.getPageSize());
    }

    @Test
    void mapsPublicSortKeyToProperty() {
        Pageable p = PageRequests.of(null, null, "name,desc", ALLOWED, DEFAULT);
        assertEquals(Sort.Direction.DESC, p.getSort().getOrderFor("fullName").getDirection());
    }

    @Test
    void rejectsUnknownSortField() {
        assertThrows(ApiException.class, () -> PageRequests.of(1, 10, "passwordHash,asc", ALLOWED, DEFAULT));
    }

    @Test
    void rejectsBadPaging() {
        assertThrows(ApiException.class, () -> PageRequests.of(0, 10, null, ALLOWED, DEFAULT));
        assertThrows(ApiException.class, () -> PageRequests.of(1, 0, null, ALLOWED, DEFAULT));
        assertThrows(ApiException.class, () -> PageRequests.of(1, 101, null, ALLOWED, DEFAULT));
    }
}
