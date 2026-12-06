package quanlythuvien.model;

/**
 * Option shown in a select of the librarian forms.
 *
 * @param id    identifier stored in the database
 * @param label human-readable label
 */
public record OptionRef(String id, String label) {

    /** @return identifier stored in the database */
    public String getId() {
        return id;
    }

    /** @return human-readable label */
    public String getLabel() {
        return label;
    }
}
