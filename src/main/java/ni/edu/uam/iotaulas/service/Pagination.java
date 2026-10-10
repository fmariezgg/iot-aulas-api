package ni.edu.uam.iotaulas.service;

import ni.edu.uam.iotaulas.exception.InvalidPaginationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

/**
 * Builds a validated Pageable: page >= 0, 1 <= size, and size is clamped to MAX_SIZE.
 */
public final class Pagination {

    public static final int DEFAULT_PAGE = 0;
    public static final int DEFAULT_SIZE = 10;
    public static final int MAX_SIZE = 50;

    // String forms for @RequestParam(defaultValue); compile-time constants derived from the ints above.
    public static final String DEFAULT_PAGE_PARAM = "" + DEFAULT_PAGE;
    public static final String DEFAULT_SIZE_PARAM = "" + DEFAULT_SIZE;

    private Pagination() {
    }

    public static Pageable of(int page, int size, Sort sort) {
        if (page < 0) {
            throw new InvalidPaginationException("page must be 0 or greater");
        }
        if (size < 1) {
            throw new InvalidPaginationException("size must be 1 or greater");
        }
        return PageRequest.of(page, Math.min(size, MAX_SIZE), sort);
    }
}
