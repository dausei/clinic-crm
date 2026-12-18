package kz.kbtu.clinic.util;

import kz.kbtu.clinic.exception.ApiException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import java.util.Map;

/** Builds a safe Pageable from ?page=&size=&sort=field,dir (1-based page, whitelisted sort fields). */
public final class PageRequests {
    public static final int DEFAULT_SIZE = 20;
    public static final int MAX_SIZE = 100;

    private PageRequests() {}

    /**
     * @param allowedSort maps the public sort key (what the client sends) to the entity property
     * @param defaultSort used when {@code sort} is absent
     */
    public static Pageable of(Integer page, Integer size, String sort, Map<String, String> allowedSort, Sort defaultSort) {
        int p = page == null ? 1 : page;
        int s = size == null ? DEFAULT_SIZE : size;
        if (p < 1) throw ApiException.badRequest("page must be >= 1");
        if (s < 1 || s > MAX_SIZE) throw ApiException.badRequest("size must be between 1 and " + MAX_SIZE);
        return PageRequest.of(p - 1, s, parseSort(sort, allowedSort, defaultSort));
    }

    public static Sort parseSort(String sort, Map<String, String> allowedSort, Sort defaultSort) {
        if (sort == null || sort.isBlank()) return defaultSort;
        String[] parts = sort.split(",");
        String property = allowedSort.get(parts[0].trim());
        if (property == null) {
            throw ApiException.badRequest("Unknown sort field '" + parts[0].trim() + "'. Allowed: " + String.join(", ", allowedSort.keySet()));
        }
        Sort.Direction dir = Sort.Direction.ASC;
        if (parts.length > 1) {
            String d = parts[1].trim().toLowerCase();
            if (d.equals("desc")) dir = Sort.Direction.DESC;
            else if (!d.equals("asc")) throw ApiException.badRequest("Sort direction must be asc or desc");
        }
        // id as a tie-breaker keeps pagination stable
        return Sort.by(dir, property).and(Sort.by(Sort.Direction.ASC, "id"));
    }
}
