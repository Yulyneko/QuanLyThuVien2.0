package quanlythuvien.model;

/**
 * Supplier shown on the supplier management screens and in the purchase form.
 *
 * @param id      supplier primary key
 * @param name    display name, required
 * @param contact contact person or phone, may be {@code null}
 * @param address postal address, may be {@code null}
 * @param email   contact email, may be {@code null}
 */
public record Supplier(String id, String name, String contact, String address, String email) {

    /** @return supplier primary key */
    public String getId() {
        return id;
    }

    /** @return display name */
    public String getName() {
        return name;
    }

    /** @return contact person or phone, may be {@code null} */
    public String getContact() {
        return contact;
    }

    /** @return postal address, may be {@code null} */
    public String getAddress() {
        return address;
    }

    /** @return contact email, may be {@code null} */
    public String getEmail() {
        return email;
    }
}
