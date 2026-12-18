package kz.kbtu.clinic.util;

import org.springframework.data.domain.Page;

import java.util.List;
import java.util.function.Function;

/** Uniform envelope for every paginated list. {@code page} is 1-based. */
public record PageResponse<T>(List<T> items, int page, int size, long totalItems, int totalPages) {

    public static <E, T> PageResponse<T> of(Page<E> page, Function<E, T> mapper) {
        return new PageResponse<>(
                page.getContent().stream().map(mapper).toList(),
                page.getNumber() + 1,
                page.getSize(),
                page.getTotalElements(),
                page.getTotalPages());
    }
}
