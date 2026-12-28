package quanlythuvien.dao;

/**
 * Catalog search facets passed to {@link DocumentDao}.
 *
 * @param keyword       title fragment, may be {@code null}
 * @param categoryId    category filter, may be {@code null}
 * @param docType       document type code, may be {@code null}
 * @param availableOnly when true, keep documents with an available copy
 * @param sort          {@code title}, {@code newest}, {@code available};
 *                      any other value falls back to title order
 */
public record DocumentSearch(String keyword, String categoryId, String docType,
                             boolean availableOnly, String sort) {
}
