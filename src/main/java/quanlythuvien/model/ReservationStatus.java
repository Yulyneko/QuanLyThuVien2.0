package quanlythuvien.model;

/**
 * Reservation lifecycle, mirroring the {@code reservation.status} enum.
 */
public enum ReservationStatus {
    PENDING,
    FULFILLED,
    CANCELLED,
    EXPIRED;

    /**
     * Vietnamese label shown on the reservation screens.
     *
     * @return display label
     */
    public String label() {
        return switch (this) {
            case PENDING -> "Đang chờ";
            case FULFILLED -> "Đã nhận sách";
            case CANCELLED -> "Đã huỷ";
            case EXPIRED -> "Hết hạn giữ chỗ";
        };
    }
}
