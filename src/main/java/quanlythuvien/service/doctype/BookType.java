package quanlythuvien.service.doctype;

/**
 * Printed book: the only kind that stores an ISBN and a page count.
 */
public final class BookType extends DocumentType {

    /**
     * Creates the book kind.
     */
    public BookType() {
        super("BOOK", "Sách in");
    }

    @Override
    public boolean allowsPhysicalCopies() {
        return true;
    }

    @Override
    public boolean storesBookDetails() {
        return true;
    }

    @Override
    protected String usageNote() {
        return "sách in, mượn tại quầy hoặc tự lấy bằng mã QR.";
    }
}
