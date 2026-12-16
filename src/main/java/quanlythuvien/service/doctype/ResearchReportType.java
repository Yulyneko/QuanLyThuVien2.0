package quanlythuvien.service.doctype;

/**
 * Research report: a bound copy kept for in-library reading.
 */
public final class ResearchReportType extends DocumentType {

    /**
     * Creates the research-report kind.
     */
    public ResearchReportType() {
        super("RESEARCH_REPORT", "Báo cáo nghiên cứu");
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
        return "báo cáo nghiên cứu, bản in lưu trữ, mượn tại quầy.";
    }
}
