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

    /**
     * Bean-style accessor so JSP EL can read the barcode.
     *
     * @return copy barcode
     */
    public String getBarcode() {
        return barcode;
    }

    /**
     * Bean-style accessor so JSP EL can read the status.
     *
     * @return copy status name
     */
    public String getStatus() {
        return status;
    }

    /**
     * Vietnamese status label shown on the detail page, falling back to the raw
     * stored value when it is not a known status.
     *
     * @return display label, never {@code null}
     */
    public String getStatusLabel() {
        for (CopyStatus value : CopyStatus.values()) {
            if (value.name().equals(status)) {
                return value.getStatusLabel();
            }
        }
        return status == null ? "" : status;
    }

    /**
     * Bean-style accessor so JSP EL can read the shelf address.
     *
     * @return zone, shelf, row and slot joined for display, may be {@code null}
     */
    public String getLocationLabel() {
        return locationLabel;
    }
}
