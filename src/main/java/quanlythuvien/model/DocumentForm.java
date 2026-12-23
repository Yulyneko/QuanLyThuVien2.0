package quanlythuvien.model;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * Mutable input model for the librarian document form.
 * <p>
 * Every value is kept as the raw string submitted by the browser, so an invalid
 * form can be re-rendered with the user's input intact. The service validates
 * the values and normalizes them in place before the DAO stores them. Numeric
 * accessors throw {@link NumberFormatException} when called on unvalidated
 * input; call them only after validation.
 * </p>
 */
public class DocumentForm {

    private String documentId;
    private String title;
    private String docType;
    private String categoryId;
    private String publisherId;
    private String publishYear;
    private String price;
    private String loanPolicyId;
    private String description;
    private String isbn;
    private String edition;
    private String pageCount;
    private String issueNumber;
    private String frequency;
    private String fileFormat;
    private String fileSizeMb;
    private String downloadLink;
    private String institution;
    private String researchField;
    private List<String> authorIds = new ArrayList<>();

    /** @return document primary key; {@code null} while creating */
    public String getDocumentId() {
        return documentId;
    }

    /** @param documentId document primary key */
    public void setDocumentId(String documentId) {
        this.documentId = documentId;
    }

    /** @return title as submitted */
    public String getTitle() {
        return title;
    }

    /** @param title title as submitted */
    public void setTitle(String title) {
        this.title = title;
    }

    /** @return document type as submitted */
    public String getDocType() {
        return docType;
    }

    /** @param docType document type as submitted */
    public void setDocType(String docType) {
        this.docType = docType;
    }

    /** @return category id, may be blank */
    public String getCategoryId() {
        return categoryId;
    }

    /** @param categoryId category id */
    public void setCategoryId(String categoryId) {
        this.categoryId = categoryId;
    }

    /** @return publisher id, may be blank */
    public String getPublisherId() {
        return publisherId;
    }

    /** @param publisherId publisher id */
    public void setPublisherId(String publisherId) {
        this.publisherId = publisherId;
    }

    /** @return publish year as submitted */
    public String getPublishYear() {
        return publishYear;
    }

    /** @param publishYear publish year as submitted */
    public void setPublishYear(String publishYear) {
        this.publishYear = publishYear;
    }

    /** @return price in VND as submitted */
    public String getPrice() {
        return price;
    }

    /** @param price price in VND as submitted */
    public void setPrice(String price) {
        this.price = price;
    }

    /** @return loan policy id */
    public String getLoanPolicyId() {
        return loanPolicyId;
    }

    /** @param loanPolicyId loan policy id */
    public void setLoanPolicyId(String loanPolicyId) {
        this.loanPolicyId = loanPolicyId;
    }

    /** @return free-text description, may be blank */
    public String getDescription() {
        return description;
    }

    /** @param description free-text description */
    public void setDescription(String description) {
        this.description = description;
    }

    /** @return ISBN for books, may be blank */
    public String getIsbn() {
        return isbn;
    }

    /** @param isbn ISBN for books */
    public void setIsbn(String isbn) {
        this.isbn = isbn;
    }

    /** @return page count for books as submitted */
    public String getPageCount() {
        return pageCount;
    }

    /** @param pageCount page count for books as submitted */
    public void setPageCount(String pageCount) {
        this.pageCount = pageCount;
    }

    /** @return edition statement for books, may be blank */
    public String getEdition() {
        return edition;
    }

    /** @param edition edition statement for books */
    public void setEdition(String edition) {
        this.edition = edition;
    }

    /** @return issue number for magazines, may be blank */
    public String getIssueNumber() {
        return issueNumber;
    }

    /** @param issueNumber issue number for magazines */
    public void setIssueNumber(String issueNumber) {
        this.issueNumber = issueNumber;
    }

    /** @return publication frequency for magazines, may be blank */
    public String getFrequency() {
        return frequency;
    }

    /** @param frequency publication frequency for magazines */
    public void setFrequency(String frequency) {
        this.frequency = frequency;
    }

    /** @return file format for ebooks, may be blank */
    public String getFileFormat() {
        return fileFormat;
    }

    /** @param fileFormat file format for ebooks */
    public void setFileFormat(String fileFormat) {
        this.fileFormat = fileFormat;
    }

    /** @return file size in MB as submitted for ebooks */
    public String getFileSizeMb() {
        return fileSizeMb;
    }

    /** @param fileSizeMb file size in MB as submitted for ebooks */
    public void setFileSizeMb(String fileSizeMb) {
        this.fileSizeMb = fileSizeMb;
    }

    /** @return download link for ebooks, may be blank */
    public String getDownloadLink() {
        return downloadLink;
    }

    /** @param downloadLink download link for ebooks */
    public void setDownloadLink(String downloadLink) {
        this.downloadLink = downloadLink;
    }

    /** @return issuing institution for research reports, may be blank */
    public String getInstitution() {
        return institution;
    }

    /** @param institution issuing institution for research reports */
    public void setInstitution(String institution) {
        this.institution = institution;
    }

    /** @return research field for research reports, may be blank */
    public String getResearchField() {
        return researchField;
    }

    /** @param researchField research field for research reports */
    public void setResearchField(String researchField) {
        this.researchField = researchField;
    }

    /**
     * Author ids ticked in the form; empty when the document has no author.
     *
     * @return immutable copy, never {@code null}
     */
    public List<String> getAuthorIds() {
        return List.copyOf(authorIds);
    }

    /**
     * Replaces the selected authors.
     *
     * @param authorIds ids from {@code document_author}, {@code null} treated as empty
     */
    public void setAuthorIds(List<String> authorIds) {
        this.authorIds = authorIds == null ? new ArrayList<>() : new ArrayList<>(authorIds);
    }

    /**
     * Parses the submitted price.
     *
     * @return price, or {@code null} when blank
     * @throws NumberFormatException when the value is not a decimal number
     */
    public BigDecimal priceValue() {
        return parsePrice(price);
    }

    /**
     * Parses the submitted publish year.
     *
     * @return year, or {@code null} when blank
     * @throws NumberFormatException when the value is not an integer
     */
    public Integer publishYearValue() {
        return parseIntOrNull(publishYear);
    }

    /**
     * Parses the submitted page count.
     *
     * @return page count, or {@code null} when blank
     * @throws NumberFormatException when the value is not an integer
     */
    public Integer pageCountValue() {
        return parseIntOrNull(pageCount);
    }

    /**
     * Parses the submitted ebook file size.
     *
     * @return file size in MB, or {@code null} when blank
     * @throws NumberFormatException when the value is not a decimal number
     */
    public BigDecimal fileSizeMbValue() {
        return parsePrice(fileSizeMb);
    }

    private static Integer parseIntOrNull(String value) {
        if (isBlank(value)) {
            return null;
        }
        return Integer.valueOf(value.trim());
    }

    private static BigDecimal parsePrice(String value) {
        if (isBlank(value)) {
            return null;
        }
        return new BigDecimal(value.trim());
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
