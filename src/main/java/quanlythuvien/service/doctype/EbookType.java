package quanlythuvien.service.doctype;

/**
 * Electronic book: no physical copy, so it can be neither lent nor reserved.
 */
public final class EbookType extends DocumentType {

    /**
     * Creates the ebook kind.
     */
    public EbookType() {
        super("EBOOK", "Tài liệu điện tử");
    }

    @Override
    public boolean allowsPhysicalCopies() {
        return false;
    }

    @Override
    public boolean storesBookDetails() {
        return false;
    }

    @Override
    public boolean isReservable() {
        return false;
    }

    @Override
    protected String usageNote() {
        return "đọc trực tuyến qua liên kết tải, không có bản sao để mượn hoặc đặt trước.";
    }
}
