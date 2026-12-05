package quanlythuvien.model;

/**
 * Category option for the catalog filter.
 *
 * @param id   category primary key
 * @param name display name
 */
public record CategoryRef(String id, String name) {

    /** @return category primary key */
    public String getId() {
        return id;
    }

    /** @return display name */
    public String getName() {
        return name;
    }
}
