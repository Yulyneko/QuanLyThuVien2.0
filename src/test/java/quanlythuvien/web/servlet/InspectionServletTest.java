package quanlythuvien.web.servlet;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import quanlythuvien.model.DamageLevel;
import quanlythuvien.model.FineSummary;
import quanlythuvien.model.FineType;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("InspectionServlet - confirmation flash message")
class InspectionServletTest {

    private static final String LOAN_ID = "L010";

    @Test
    @DisplayName("overdue fine shows whole dong with grouped digits, no decimals")
    void message_OverdueFine_FormatsMoneyWithoutDecimals() {
        FineSummary fine = fine(FineType.OVERDUE, null, "2975.00");

        String message = InspectionServlet.message(LOAN_ID, null, List.of(fine));

        assertThat(message)
                .isEqualTo("Đã hoàn tất kiểm tra phiếu L010, phát sinh phạt 2\u00A0975 đ");
    }

    @Test
    @DisplayName("fractional fine total is rounded half up before display")
    void message_HalfDong_RoundsHalfUp() {
        FineSummary half = fine(FineType.DAMAGE, DamageLevel.LIGHT, "2975.50");

        String message = InspectionServlet.message(LOAN_ID, DamageLevel.LIGHT, List.of(half));

        assertThat(message)
                .isEqualTo("Đã ghi nhận bản sao hỏng cho phiếu L010, phát sinh phạt 2\u00A0976 đ");
    }

    @Test
    @DisplayName("lost copy head is used for a LOST inspection")
    void message_LostCopy_UsesLostHead() {
        FineSummary fine = fine(FineType.LOST, null, "93500.00");

        String message = InspectionServlet.message(LOAN_ID, DamageLevel.LOST, List.of(fine));

        assertThat(message)
                .isEqualTo("Đã ghi nhận mất bản sao của phiếu L010, phát sinh phạt 93\u00A0500 đ");
    }

    @Test
    @DisplayName("no fines reports no charge")
    void message_NoFines_ReportsNoCharge() {
        String message = InspectionServlet.message(LOAN_ID, null, List.of());

        assertThat(message)
                .isEqualTo("Đã hoàn tất kiểm tra phiếu L010, không phát sinh phạt");
    }

    private static FineSummary fine(FineType type, DamageLevel damageLevel, String amount) {
        return new FineSummary("CP013", LOAN_ID, "P001", "Nguyễn Văn A", "DG001", type,
                damageLevel, new BigDecimal("85000"), 7, new BigDecimal(amount), false,
                (LocalDate) null, null, null);
    }
}
