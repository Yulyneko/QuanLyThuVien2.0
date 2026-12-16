package quanlythuvien.service.doctype;

/**
 * Magazine issue: a physical item without ISBN or page count.
 */
public final class MagazineType extends DocumentType {

    /**
     * Creates the magazine kind.
     */
    public MagazineType() {
        super("MAGAZINE", "Tạp chí");
    }

    @Override
    public boolean allowsPhysicalCopies() {
        return true;
    }

    @Override
    public boolean storesBookDetails() {
        return false;
    }

    @Override
    protected String usageNote() {
        return "số báo định kỳ, mượn tại quầy như sách in.";
    }
}
