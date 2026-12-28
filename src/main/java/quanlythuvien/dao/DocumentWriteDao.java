package quanlythuvien.dao;

import quanlythuvien.model.DocumentForm;

import java.util.List;
import java.util.Optional;

/**
 * Write-side access to the bibliographic tables.
 * <p>
 * Kept separate from the read-only {@link DocumentDao} so the public catalog
 * cannot accidentally expose write operations.
 * </p>
 */
public interface DocumentWriteDao {

    /**
     * Inserts a document and its kind-specific detail row.
     *
     * @param form validated document input
     * @return the generated document id
     */
    String create(DocumentForm form);

    /**
     * Updates a document, refreshes its kind-specific detail row and removes
     * detail rows of the other kinds.
     *
     * @param documentId document primary key
     * @param form       validated document input
     */
    void update(String documentId, DocumentForm form);

    /**
     * Loads a document into the edit form.
     *
     * @param documentId document primary key
     * @return the form values, or empty when the document does not exist
     */
    Optional<DocumentForm> findForm(String documentId);

    /**
     * Lists the author names currently linked to a document.
     *
     * @param documentId document primary key
     * @return author names ordered by name, empty when the document has none
     */
    List<String> authorNamesOf(String documentId);
}
