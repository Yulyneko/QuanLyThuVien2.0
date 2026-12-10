package quanlythuvien.dao;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import quanlythuvien.model.DamageLevel;
import quanlythuvien.model.FineSummary;
import quanlythuvien.model.FineType;

import java.lang.reflect.Proxy;
import java.math.BigDecimal;
import java.sql.ResultSet;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Row mapping of the fine summary query.
 */
@DisplayName("FineSummaryMapper - map mot dong fine_record")
class FineSummaryMapperTest {

    @Test
    @DisplayName("map du cot, co mien phat va muc hong")
    void map_FullRow() throws Exception {
        Map<String, Object> columns = new HashMap<>();
        columns.put("id", "F00000001");
        columns.put("loan_id", "L00000001");
        columns.put("reader_id", "P00000001");
        columns.put("full_name", "Nguyễn Văn A");
        columns.put("card_number", "SV001");
        columns.put("fine_type", "DAMAGE");
        columns.put("damage_level", "HEAVY");
        columns.put("base_price", new BigDecimal("10000.00"));
        columns.put("days_late", 3);
        columns.put("amount", new BigDecimal("5000.00"));
        columns.put("paid", false);
        columns.put("payment_date", LocalDate.of(2026, 12, 9));
        columns.put("waived_reason", "Mất thẻ");
        columns.put("waived_by", "ADMIN1");

        FineSummary summary = FineSummaryMapper.map(stub(columns));

        assertThat(summary.fineId()).isEqualTo("F00000001");
        assertThat(summary.loanId()).isEqualTo("L00000001");
        assertThat(summary.readerId()).isEqualTo("P00000001");
        assertThat(summary.readerName()).isEqualTo("Nguyễn Văn A");
        assertThat(summary.cardNumber()).isEqualTo("SV001");
        assertThat(summary.fineType()).isEqualTo(FineType.DAMAGE);
        assertThat(summary.damageLevel()).isEqualTo(DamageLevel.HEAVY);
        assertThat(summary.basePrice()).isEqualByComparingTo("10000.00");
        assertThat(summary.daysLate()).isEqualTo(3);
        assertThat(summary.amount()).isEqualByComparingTo("5000.00");
        assertThat(summary.paid()).isFalse();
        assertThat(summary.paymentDate()).isEqualTo(LocalDate.of(2026, 12, 9));
        assertThat(summary.waivedReason()).isEqualTo("Mất thẻ");
        assertThat(summary.waivedBy()).isEqualTo("ADMIN1");
        assertThat(summary.isWaived()).isTrue();
    }

    @Test
    @DisplayName("map dong chua mien phat, khong co muc hong")
    void map_OverdueRowWithoutWaiver() throws Exception {
        Map<String, Object> columns = new HashMap<>();
        columns.put("id", "F00000002");
        columns.put("loan_id", "L00000002");
        columns.put("reader_id", "P00000002");
        columns.put("full_name", "Trần Thị B");
        columns.put("card_number", "SV002");
        columns.put("fine_type", "OVERDUE");
        columns.put("base_price", new BigDecimal("10000.00"));
        columns.put("days_late", 1);
        columns.put("amount", new BigDecimal("50.00"));
        columns.put("paid", true);

        FineSummary summary = FineSummaryMapper.map(stub(columns));

        assertThat(summary.fineType()).isEqualTo(FineType.OVERDUE);
        assertThat(summary.damageLevel()).isNull();
        assertThat(summary.amount()).isEqualByComparingTo("50.00");
        assertThat(summary.isWaived()).isFalse();
        assertThat(summary.paymentDate()).isNull();
    }

    private static ResultSet stub(Map<String, Object> columns) {
        return (ResultSet) Proxy.newProxyInstance(
                FineSummaryMapperTest.class.getClassLoader(),
                new Class<?>[]{ResultSet.class},
                (proxy, method, args) -> {
                    switch (method.getName()) {
                        case "getString":
                            return columns.get((String) args[0]);
                        case "getBigDecimal":
                            return columns.get((String) args[0]);
                        case "getInt":
                            Object number = columns.get((String) args[0]);
                            return number == null ? 0 : number;
                        case "getBoolean":
                            return Boolean.TRUE.equals(columns.get((String) args[0]));
                        case "getObject":
                            return columns.get((String) args[0]);
                        case "toString":
                            return "ResultSetStub";
                        case "hashCode":
                            return System.identityHashCode(proxy);
                        case "equals":
                            return proxy == args[0];
                        default:
                            throw new UnsupportedOperationException(method.getName());
                    }
                });
    }
}
