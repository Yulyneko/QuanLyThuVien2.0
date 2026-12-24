package quanlythuvien.model;

/**
 * Reader category stored in {@code reader_detail.reader_type}.
 */
public enum ReaderType {

    STUDENT,
    LECTURER,
    STAFF;

    /**
     * Vietnamese label shown on the reader pages.
     *
     * @return display label
     */
    public String label() {
        return switch (this) {
            case STUDENT -> "Sinh viên";
            case LECTURER -> "Giảng viên";
            case STAFF -> "Cán bộ";
        };
    }
}
