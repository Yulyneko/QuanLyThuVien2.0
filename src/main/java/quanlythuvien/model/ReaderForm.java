package quanlythuvien.model;

/**
 * Mutable form backing the reader create/update page. Values stay as raw
 * strings so the service can validate and normalize them.
 */
public class ReaderForm {

    private String personId;
    private String username;
    private String fullName;
    private String email;
    private String phone;
    private String address;
    private String cardNumber;
    private String readerType;
    private String membershipDate;
    private boolean active = true;
    private boolean activePresent;
    private String password;
    private String passwordHash;

    /** @return person primary key, {@code null} when creating */
    public String getPersonId() {
        return personId;
    }

    /**
     * @param personId person primary key
     */
    public void setPersonId(String personId) {
        this.personId = personId;
    }

    /** @return login name */
    public String getUsername() {
        return username;
    }

    /**
     * @param username login name
     */
    public void setUsername(String username) {
        this.username = username;
    }

    /** @return display name */
    public String getFullName() {
        return fullName;
    }

    /**
     * @param fullName display name
     */
    public void setFullName(String fullName) {
        this.fullName = fullName;
    }

    /** @return optional email */
    public String getEmail() {
        return email;
    }

    /**
     * @param email optional email
     */
    public void setEmail(String email) {
        this.email = email;
    }

    /** @return optional phone */
    public String getPhone() {
        return phone;
    }

    /**
     * @param phone optional phone
     */
    public void setPhone(String phone) {
        this.phone = phone;
    }

    /** @return optional address */
    public String getAddress() {
        return address;
    }

    /**
     * @param address optional address
     */
    public void setAddress(String address) {
        this.address = address;
    }

    /** @return card code */
    public String getCardNumber() {
        return cardNumber;
    }

    /**
     * @param cardNumber card code
     */
    public void setCardNumber(String cardNumber) {
        this.cardNumber = cardNumber;
    }

    /** @return reader category name */
    public String getReaderType() {
        return readerType;
    }

    /**
     * @param readerType reader category name
     */
    public void setReaderType(String readerType) {
        this.readerType = readerType;
    }

    /** @return ISO membership date */
    public String getMembershipDate() {
        return membershipDate;
    }

    /**
     * @param membershipDate ISO membership date
     */
    public void setMembershipDate(String membershipDate) {
        this.membershipDate = membershipDate;
    }

    /** @return true when the card is active */
    public boolean isActive() {
        return active;
    }

    /**
     * @param active card active flag
     */
    public void setActive(boolean active) {
        this.active = active;
    }

    /** @return true when the form explicitly submitted the active marker */
    public boolean isActivePresent() {
        return activePresent;
    }

    /**
     * @param activePresent true when the form explicitly submitted the active marker
     */
    public void setActivePresent(boolean activePresent) {
        this.activePresent = activePresent;
    }

    /** @return raw password as typed; never rendered back to the page */
    public String getPassword() {
        return password;
    }

    /**
     * @param password raw password as typed
     */
    public void setPassword(String password) {
        this.password = password;
    }

    /** @return PBKDF2 hash prepared by the service; {@code null} when unchanged */
    public String getPasswordHash() {
        return passwordHash;
    }

    /**
     * @param passwordHash PBKDF2 hash to store
     */
    public void setPasswordHash(String passwordHash) {
        this.passwordHash = passwordHash;
    }
}
