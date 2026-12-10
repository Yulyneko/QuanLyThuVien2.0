package quanlythuvien.dao;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;

import quanlythuvien.model.DamageLevel;
import quanlythuvien.model.FineSummary;
import quanlythuvien.model.FineType;

/**
 * Maps one {@code fine_record} row to a {@link FineSummary}.
 */
final class FineSummaryMapper {

    private FineSummaryMapper() {
    }

    /**
     * @param resultSet row positioned on a fine summary query
     * @return mapped summary
     * @throws SQLException when a column cannot be read
     */
    static FineSummary map(ResultSet resultSet) throws SQLException {
        String damage = resultSet.getString("damage_level");
        return new FineSummary(
                resultSet.getString("id"),
                resultSet.getString("loan_id"),
                resultSet.getString("reader_id"),
                resultSet.getString("full_name"),
                resultSet.getString("card_number"),
                FineType.valueOf(resultSet.getString("fine_type")),
                damage == null ? null : DamageLevel.valueOf(damage),
                resultSet.getBigDecimal("base_price"),
                resultSet.getInt("days_late"),
                resultSet.getBigDecimal("amount"),
                resultSet.getBoolean("paid"),
                resultSet.getObject("payment_date", LocalDate.class),
                resultSet.getString("waived_reason"),
                resultSet.getString("waived_by"));
    }
}
