package kz.kbtu.clinic;

import kz.kbtu.clinic.util.Texts;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class TextsTest {

    @Test
    void normalizesPhones() {
        assertEquals("+77011234567", Texts.normalizePhone("8 (701) 123-45-67"));
        assertEquals("+77011234567", Texts.normalizePhone("+7 701 123 45 67"));
        assertEquals("+77011234567", Texts.normalizePhone("77011234567"));
    }

    @Test
    void rejectsGarbagePhones() {
        assertNull(Texts.normalizePhone("12345"));
        assertNull(Texts.normalizePhone("abc"));
        assertNull(Texts.normalizePhone(null));
    }

    @Test
    void slugifiesCyrillicNames() {
        assertEquals("klinika-estel", Texts.slugify("Клиника Эстель"));
        assertEquals("estel-cosmetology", Texts.slugify("  Estel  Cosmetology!! "));
        assertEquals("clinic", Texts.slugify("!!!"));
    }

    @Test
    void escapesLikeWildcards() {
        assertEquals("%50\\%\\_off%", Texts.likeContains("50%_OFF"));
    }
}
