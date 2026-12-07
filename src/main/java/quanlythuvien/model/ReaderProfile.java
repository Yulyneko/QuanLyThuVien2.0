package quanlythuvien.model;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Reader row combining {@code person} and {@code reader_detail}.
 *
 * @param personId        person primary key
 * @param username        login name
 * @param fullName        display name
 * @param email           optional email
 * @param phone           optional phone
 * @param address         optional address
 * @param cardNumber      library card code
 * @param readerType      reader category ([{@code STUDENT}, {@code LECTURER}, {@code STAFF}])
 * @param membershipDate  card issue date
 * @param active          card active flag; {@code false} means locked
 * @param lockedUntil     temporary login lock, may be {@code null}
 * @param maxBooksAllowed quota stored in the database
 */
public record ReaderProfile(
        String personId,
        String username,
        String fullName,
        String email,
        String phone,
        String address,
        String cardNumber,
        ReaderType readerType,
        LocalDate membershipDate,
        boolean active,
        LocalDateTime lockedUntil,
        int maxBooksAllowed) {

    // Bean-style getters so JSP EL 3.0 resolves the properties.

    /** @return person primary key */
    public String getPersonId() {
        return personId;
    }

    /** @return login name */
    public String getUsername() {
        return username;
    }

    /** @return display name */
    public String getFullName() {
        return fullName;
    }

    /** @return email, may be {@code null} */
    public String getEmail() {
        return email;
    }

    /** @return phone, may be {@code null} */
    public String getPhone() {
        return phone;
    }

    /** @return address, may be {@code null} */
    public String getAddress() {
        return address;
    }

    /** @return card code */
    public String getCardNumber() {
        return cardNumber;
    }

    /** @return reader category */
    public ReaderType getReaderType() {
        return readerType;
    }

    /** @return Vietnamese category label */
    public String getReaderTypeLabel() {
        return readerType == null ? "" : readerType.label();
    }

    /** @return card issue date */
    public LocalDate getMembershipDate() {
        return membershipDate;
    }

    /** @return true when the card is active */
    public boolean isActive() {
        return active;
    }

    /** @return temporary login lock, may be {@code null} */
    public LocalDateTime getLockedUntil() {
        return lockedUntil;
    }

    /** @return quota stored in the database */
    public int getMaxBooksAllowed() {
        return maxBooksAllowed;
    }
}
