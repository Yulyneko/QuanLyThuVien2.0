package quanlythuvien.service;

import quanlythuvien.dao.DataAccessException;
import quanlythuvien.dao.SupplierDao;
import quanlythuvien.error.LibraryException;
import quanlythuvien.model.Supplier;

import java.sql.SQLException;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Validates and stores supplier records.
 */
public final class SupplierService {

    private static final int MAX_NAME_LENGTH = 150;
    private static final int MAX_CONTACT_LENGTH = 100;
    private static final int MAX_ADDRESS_LENGTH = 255;
    private static final int MAX_EMAIL_LENGTH = 100;
    private static final Pattern EMAIL_PATTERN =
            Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");
    private static final String MISSING = "Không tìm thấy nhà cung cấp ";
    private static final String HAS_ORDERS = "Không thể xoá nhà cung cấp vì đang có đơn mua";

    private final SupplierDao supplierDao;

    /**
     * Creates the service.
     *
     * @param supplierDao supplier persistence
     */
    public SupplierService(SupplierDao supplierDao) {
        this.supplierDao = Objects.requireNonNull(supplierDao, "supplierDao");
    }

    /**
     * Lists every supplier for the management screen.
     *
     * @return suppliers ordered by name then id
     */
    public List<Supplier> findAll() {
        return supplierDao.findAll();
    }

    /**
     * Reads one supplier.
     *
     * @param id supplier primary key
     * @return the supplier, empty when the id is blank or unknown
     */
    public Optional<Supplier> findById(String id) {
        String supplierId = trimToNull(id);
        if (supplierId == null) {
            return Optional.empty();
        }
        return supplierDao.findById(supplierId);
    }

    /**
     * Validates and inserts a supplier.
     *
     * @param supplier raw supplier values without an id
     * @return the generated supplier id
     * @throws LibraryException when a field is invalid
     */
    public String create(Supplier supplier) {
        Supplier valid = validated(supplier);
        return supplierDao.insert(valid);
    }

    /**
     * Validates and updates an existing supplier.
     *
     * @param supplier supplier values including the id
     * @throws LibraryException when a field is invalid or the supplier is unknown
     */
    public void update(Supplier supplier) {
        Supplier valid = validated(supplier);
        if (valid.id() == null) {
            throw new LibraryException("Mã nhà cung cấp không được để trống");
        }
        if (supplierDao.findById(valid.id()).isEmpty()) {
            throw new LibraryException(MISSING + valid.id());
        }
        supplierDao.update(valid);
    }

    /**
     * Deletes a supplier that is not referenced by any purchase order.
     *
     * @param id supplier primary key
     * @throws LibraryException when the supplier is unknown or still has orders
     */
    public void delete(String id) {
        String supplierId = trimToNull(id);
        if (supplierId == null) {
            throw new LibraryException("Mã nhà cung cấp không được để trống");
        }
        if (supplierDao.findById(supplierId).isEmpty()) {
            throw new LibraryException(MISSING + supplierId);
        }
        if (supplierDao.countOrders(supplierId) > 0) {
            throw new LibraryException(HAS_ORDERS);
        }
        try {
            supplierDao.delete(supplierId);
        } catch (DataAccessException e) {
            if (isForeignKeyViolation(e)) {
                throw new LibraryException(HAS_ORDERS, e);
            }
            throw e;
        }
    }

    private static Supplier validated(Supplier supplier) {
        if (supplier == null) {
            throw new LibraryException("Thông tin nhà cung cấp không được để trống");
        }
        String id = trimToNull(supplier.id());
        String name = requiredName(supplier.name());
        String contact = optionalField(supplier.contact(), MAX_CONTACT_LENGTH,
                "Thông tin liên hệ");
        String address = optionalField(supplier.address(), MAX_ADDRESS_LENGTH, "Địa chỉ");
        String email = validEmail(supplier.email());
        return new Supplier(id, name, contact, address, email);
    }

    private static String requiredName(String raw) {
        String name = trimToNull(raw);
        if (name == null) {
            throw new LibraryException("Tên nhà cung cấp không được để trống");
        }
        if (name.length() > MAX_NAME_LENGTH) {
            throw new LibraryException("Tên nhà cung cấp không được vượt quá "
                    + MAX_NAME_LENGTH + " ký tự");
        }
        return name;
    }

    private static String optionalField(String raw, int maxLength, String label) {
        String value = trimToNull(raw);
        if (value != null && value.length() > maxLength) {
            throw new LibraryException(label + " không được vượt quá "
                    + maxLength + " ký tự");
        }
        return value;
    }

    private static String validEmail(String raw) {
        String email = trimToNull(raw);
        if (email == null) {
            return null;
        }
        if (email.length() > MAX_EMAIL_LENGTH || !EMAIL_PATTERN.matcher(email).matches()) {
            throw new LibraryException("Email không hợp lệ");
        }
        return email;
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private static boolean isForeignKeyViolation(DataAccessException failure) {
        Throwable cause = failure.getCause();
        while (cause != null) {
            if (cause instanceof SQLException) {
                String message = cause.getMessage();
                if (message != null
                        && message.toLowerCase(Locale.ROOT).contains("fk_po_supplier")) {
                    return true;
                }
            }
            cause = cause.getCause();
        }
        return false;
    }
}
