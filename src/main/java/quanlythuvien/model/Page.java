package quanlythuvien.model;

import java.util.List;

/**
 * Immutable slice of a larger result set.
 *
 * @param items rows on this page
 * @param page  1-based page number
 * @param size  requested page size
 * @param total total number of matching rows
 * @param <T>   row type
 */
public record Page<T>(List<T> items, int page, int size, long total) {

    /**
     * Copies the row list so callers cannot mutate the page afterwards.
     *
     * @param items rows on this page
     * @param page  1-based page number
     * @param size  requested page size
     * @param total total number of matching rows
     */
    public Page {
        items = List.copyOf(items);
    }
}
