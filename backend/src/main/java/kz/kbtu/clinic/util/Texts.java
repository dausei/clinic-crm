package kz.kbtu.clinic.util;

import java.text.Normalizer;
import java.util.Locale;
import java.util.Map;

public final class Texts {
    private Texts() {}

    /** Escapes LIKE wildcards so user input is matched literally (use with escape char '\'). */
    public static String likeContains(String q) {
        String escaped = q.trim().toLowerCase(Locale.ROOT)
                .replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
        return "%" + escaped + "%";
    }

    public static String trimToNull(String s) {
        if (s == null) return null;
        String t = s.trim();
        return t.isEmpty() ? null : t;
    }

    /** "+7 (701) 123-45-67" -> "+77011234567". Returns null when the result is not a plausible phone. */
    public static String normalizePhone(String raw) {
        if (raw == null) return null;
        String cleaned = raw.replaceAll("[\\s\\-().]", "");
        if (!cleaned.matches("^\\+?[0-9]{10,15}$")) return null;
        // 8701... (KZ/RU domestic) -> +7701...
        if (cleaned.matches("^8[0-9]{10}$")) cleaned = "+7" + cleaned.substring(1);
        if (!cleaned.startsWith("+")) cleaned = "+" + cleaned;
        return cleaned;
    }

    private static final Map<Character, String> CYR = Map.ofEntries(
            Map.entry('а', "a"), Map.entry('б', "b"), Map.entry('в', "v"), Map.entry('г', "g"), Map.entry('д', "d"),
            Map.entry('е', "e"), Map.entry('ё', "e"), Map.entry('ж', "zh"), Map.entry('з', "z"), Map.entry('и', "i"),
            Map.entry('й', "y"), Map.entry('к', "k"), Map.entry('л', "l"), Map.entry('м', "m"), Map.entry('н', "n"),
            Map.entry('о', "o"), Map.entry('п', "p"), Map.entry('р', "r"), Map.entry('с', "s"), Map.entry('т', "t"),
            Map.entry('у', "u"), Map.entry('ф', "f"), Map.entry('х', "h"), Map.entry('ц', "c"), Map.entry('ч', "ch"),
            Map.entry('ш', "sh"), Map.entry('щ', "sch"), Map.entry('ы', "y"), Map.entry('э', "e"), Map.entry('ю', "yu"),
            Map.entry('я', "ya"), Map.entry('ә', "a"), Map.entry('ғ', "g"), Map.entry('қ', "k"), Map.entry('ң', "n"),
            Map.entry('ө', "o"), Map.entry('ұ', "u"), Map.entry('ү', "u"), Map.entry('һ', "h"), Map.entry('і', "i"));

    /** URL-safe slug for the public booking page. "Клиника Эстель" -> "klinika-estel". */
    public static String slugify(String name) {
        StringBuilder sb = new StringBuilder();
        for (char c : name.toLowerCase(Locale.ROOT).toCharArray()) {
            String mapped = CYR.get(c);
            sb.append(mapped != null ? mapped : String.valueOf(c));
        }
        String ascii = Normalizer.normalize(sb.toString(), Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        String slug = ascii.replaceAll("[^a-z0-9]+", "-").replaceAll("^-+|-+$", "");
        if (slug.length() > 60) slug = slug.substring(0, 60).replaceAll("-+$", "");
        return slug.isEmpty() ? "clinic" : slug;
    }
}
