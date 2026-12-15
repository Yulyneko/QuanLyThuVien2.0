package quanlythuvien.model;

/**
 * One physical copy shown on the public detail page with its shelf address,
 * read from {@code v_copy_location}.
 *
 * @param barcode       copy barcode
 * @param status        copy status name
 * @param locationLabel zone, shelf, row and slot joined for display, may be
 *                      {@code null} when the copy has no slot yet
 */
public record CopyLocation(String barcode, String status, String locationLabel) {
}
