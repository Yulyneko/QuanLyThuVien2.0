package quanlythuvien.service;

import quanlythuvien.error.LibraryException;
import quanlythuvien.dao.CategoryDao;
import quanlythuvien.dao.CopyDao;
import quanlythuvien.dao.DataAccessException;
import quanlythuvien.dao.DocumentMissingException;
import quanlythuvien.dao.DocumentWriteDao;
import quanlythuvien.dao.ReferenceDao;
import quanlythuvien.dao.SlotFullException;
import quanlythuvien.dao.SlotMissingException;
import quanlythuvien.dao.SlotPolicyMismatchException;
import quanlythuvien.model.CategoryRef;
import quanlythuvien.model.DocumentForm;
import quanlythuvien.model.OptionRef;
import quanlythuvien.service.doctype.DocumentType;
import quanlythuvien.service.doctype.DocumentTypes;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Write-side catalog use cases for librarians: create/update a document and
 * add a physical copy.
 * <p>
 * Validation and SQL-failure translation live in small collaborators; this
 * class only orchestrates them. All failures reach the UI as
 * {@link LibraryException} with a Vietnamese message.
 * </p>
 */
public final class CatalogAdminService {

    /** Earliest plausible publish year. */
    public static final int MIN_PUBLISH_YEAR = DocumentFormValidator.MIN_PUBLISH_YEAR;

    private static final int MAX_BARCODE_LENGTH = 50;

    private final DocumentWriteDao documentWriteDao;
    private final CategoryDao categoryDao;
    private final CopyDao copyDao;
    private final ReferenceDao referenceDao;

    /**
     * Creates the service.
     *
     * @param documentWriteDao document writes
     * @param categoryDao      category options
     * @param copyDao          copy writes and slot data
     * @param referenceDao     publisher and loan-policy options
     */
    public CatalogAdminService(DocumentWriteDao documentWriteDao,
                               CategoryDao categoryDao,
                               CopyDao copyDao,
                               ReferenceDao referenceDao) {
        this.documentWriteDao = Objects.requireNonNull(documentWriteDao, "documentWriteDao");
        this.categoryDao = Objects.requireNonNull(categoryDao, "categoryDao");
        this.copyDao = Objects.requireNonNull(copyDao, "copyDao");
        this.referenceDao = Objects.requireNonNull(referenceDao, "referenceDao");
    }

    /**
     * Creates a document after validating the form.
     *
     * @param form raw form values
     * @return the generated document id
     * @throws LibraryException when validation or a database constraint fails
     */
    public String createDocument(DocumentForm form) {
        DocumentFormValidator.validate(form);
        try {
            return documentWriteDao.create(form);
        } catch (DataAccessException e) {
            throw SqlFailureTranslator.documentFailure(e).orElseThrow(() -> e);
        }
    }

    /**
     * Updates a document after validating the form.
     *
     * @param documentId document primary key
     * @param form       raw form values
     * @throws LibraryException when the document is unknown, validation fails or
     *                          a database constraint fails
     */
    public void updateDocument(String documentId, DocumentForm form) {
        String id = DocumentFormValidator.requiredText(documentId,
                "Mã tài liệu không được để trống");
        DocumentForm current = documentWriteDao.findForm(id)
                .orElseThrow(() -> new LibraryException("Không tìm thấy tài liệu " + id));
        DocumentFormValidator.validate(form);
        if (!sameDocType(current.getDocType(), form.getDocType()) && copyDao.hasCopies(id)) {
            throw new LibraryException("Không thể đổi loại tài liệu khi đã có bản sao");
        }
        form.setDocumentId(id);
        try {
            documentWriteDao.update(id, form);
        } catch (DocumentMissingException e) {
            throw new LibraryException("Tài liệu không còn tồn tại", e);
        } catch (DataAccessException e) {
            throw SqlFailureTranslator.documentFailure(e).orElseThrow(() -> e);
        }
    }

    private static boolean sameDocType(String currentType, String updatedType) {
        return currentType != null && updatedType != null
                && currentType.trim().equalsIgnoreCase(updatedType.trim());
    }

    /**
     * Loads a document into the edit form.
     *
     * @param documentId document primary key, may be blank
     * @return the form values, or empty when the id is blank or unknown
     */
    public Optional<DocumentForm> findDocument(String documentId) {
        if (documentId == null || documentId.isBlank()) {
            return Optional.empty();
        }
        String id = documentId.trim();
        return documentWriteDao.findForm(id).map(form -> {
            form.setAuthorIds(documentWriteDao.authorIdsOf(id));
            return form;
        });
    }

    /**
     * Latest plausible publish year: next calendar year, computed per call so a
     * long-running JVM does not keep a stale bound.
     *
     * @return current year + 1
     */
    public static int maxPublishYear() {
        return DocumentFormValidator.maxPublishYear();
    }

    /**
     * Adds a physical copy after checking the slot capacity.
     *
     * @param documentId document the copy belongs to
     * @param barcode    unique barcode
     * @param slotId     physical slot
     * @return the generated copy id
     * @throws LibraryException when the document/slot is unknown, the slot is
     *                          full, or the barcode already exists
     */
    public String addCopy(String documentId, String barcode, String slotId) {
        String id = DocumentFormValidator.requiredText(documentId,
                "Mã tài liệu không được để trống");
        DocumentForm form = documentWriteDao.findForm(id)
                .orElseThrow(() -> new LibraryException("Không tìm thấy tài liệu " + id));
        requirePhysicalDocument(form);
        String code = DocumentFormValidator.requiredText(barcode, "Mã vạch không được để trống");
        if (code.length() > MAX_BARCODE_LENGTH) {
            throw new LibraryException("Mã vạch tối đa " + MAX_BARCODE_LENGTH + " ký tự");
        }
        String slot = DocumentFormValidator.requiredText(slotId, "Ô kệ không được để trống");
        try {
            return copyDao.addCopy(id, code, slot);
        } catch (SlotFullException e) {
            throw new LibraryException("Ô kệ đã đầy (sức chứa " + e.getCapacity() + " bản sao)", e);
        } catch (SlotPolicyMismatchException e) {
            throw new LibraryException("Ô kệ " + slot + " thuộc khu chính sách "
                    + e.getSlotPolicyId() + ", không khớp chính sách "
                    + e.getDocumentPolicyId() + " của tài liệu", e);
        } catch (SlotMissingException e) {
            throw new LibraryException("Không tìm thấy ô kệ " + slot, e);
        } catch (DataAccessException e) {
            throw SqlFailureTranslator.copyFailure(e).orElseThrow(() -> e);
        }
    }

    /**
     * Rejects a document type that has no physical copy (BR-06).
     *
     * @param form document row read back from the database
     * @throws LibraryException when the kind allows no physical copy
     */
    private static void requirePhysicalDocument(DocumentForm form) {
        if (!DocumentTypes.of(form.getDocType()).allowsPhysicalCopies()) {
            throw new LibraryException("Tài liệu điện tử không có bản sao vật lý (BR-06)");
        }
    }

    /** @return category options ordered by name */
    public List<CategoryRef> categories() {
        return categoryDao.findAll();
    }

    /** @return publisher options ordered by name */
    public List<OptionRef> publishers() {
        return referenceDao.publishers();
    }

    /** @return loan-policy options ordered by name */
    public List<OptionRef> loanPolicies() {
        return referenceDao.loanPolicies();
    }

    /** @return author options ordered by full name */
    public List<OptionRef> authors() {
        return referenceDao.authors();
    }

    /** @return document kinds shown in the catalog form */
    public List<DocumentType> documentTypes() {
        return DocumentTypes.all();
    }

    /** @return slot options ordered by id */
    public List<OptionRef> slots() {
        return copyDao.slots();
    }
}
