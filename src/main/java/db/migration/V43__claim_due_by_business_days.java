package db.migration;

import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.officefloor.hq.app.holiday.HolidayStore;
import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;

/**
 * Terms now count business days: every claim already on a sheet has its due-by worked out again as the
 * terms-th business day after its date (skipping Saturdays, Sundays and the sheet's holidays as they are now),
 * with the terms it was fixed with — the person's own terms, else their grade's in force on the claim's date,
 * else the sheet's in force on that date (14 when never set).
 */
public class V43__claim_due_by_business_days extends BaseJavaMigration {

    private static final int DEFAULT_TERMS = 14;

    private record Row(long id, String sheetId, long personId, LocalDate date) {
    }

    @Override
    public void migrate(Context context) throws Exception {
        Connection c = context.getConnection();
        List<Row> rows = new ArrayList<>();
        try (PreparedStatement ps = c.prepareStatement("SELECT id, sheet_id, person_id, claim_date FROM claim");
                ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                rows.add(new Row(rs.getLong(1), rs.getString(2), rs.getLong(3), rs.getDate(4).toLocalDate()));
            }
        }
        Map<String, Set<LocalDate>> holidays = new HashMap<>();
        try (PreparedStatement update = c.prepareStatement("UPDATE claim SET due_by = ? WHERE id = ?")) {
            for (Row row : rows) {
                Set<LocalDate> days = holidays.computeIfAbsent(row.sheetId(), s -> holidaysOf(c, s));
                int terms = termsOn(c, row);
                update.setDate(1, Date.valueOf(HolidayStore.businessDaysAfter(row.date(), terms, days)));
                update.setLong(2, row.id());
                update.addBatch();
            }
            update.executeBatch();
        }
    }

    private static Set<LocalDate> holidaysOf(Connection c, String sheetId) {
        Set<LocalDate> days = new HashSet<>();
        try (PreparedStatement ps = c.prepareStatement("SELECT holiday_date FROM holiday WHERE sheet_id = ?")) {
            ps.setString(1, sheetId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    days.add(rs.getDate(1).toLocalDate());
                }
            }
        } catch (java.sql.SQLException e) {
            throw new IllegalStateException(e);
        }
        return days;
    }

    private static int termsOn(Connection c, Row row) throws java.sql.SQLException {
        try (PreparedStatement ps = c.prepareStatement("SELECT terms FROM person WHERE id = ? AND sheet_id = ?")) {
            ps.setLong(1, row.personId());
            ps.setString(2, row.sheetId());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    int own = rs.getInt(1);
                    if (!rs.wasNull()) {
                        return own;
                    }
                }
            }
        }
        String grade = null;
        try (PreparedStatement ps = c.prepareStatement("SELECT grade FROM person_grade WHERE person_id = ? AND sheet_id = ? "
                + "AND (from_date IS NULL OR from_date <= ?) ORDER BY from_date DESC NULLS LAST, id DESC LIMIT 1")) {
            ps.setLong(1, row.personId());
            ps.setString(2, row.sheetId());
            ps.setDate(3, Date.valueOf(row.date()));
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    grade = rs.getString(1);
                }
            }
        }
        Integer t = grade == null ? null : settingOn(c, row.sheetId(), "terms-" + grade, row.date());
        if (t == null) {
            t = settingOn(c, row.sheetId(), "terms", row.date());
        }
        return t == null ? DEFAULT_TERMS : t;
    }

    private static Integer settingOn(Connection c, String sheetId, String key, LocalDate date) throws java.sql.SQLException {
        try (PreparedStatement ps = c.prepareStatement("SELECT setting_value FROM sheet_setting_dated WHERE sheet_id = ? "
                + "AND setting_key = ? AND from_date <= ? ORDER BY from_date DESC LIMIT 1")) {
            ps.setString(1, sheetId);
            ps.setString(2, key);
            ps.setDate(3, Date.valueOf(date));
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    String v = rs.getString(1);
                    return v == null || v.isBlank() ? null : Integer.valueOf(v.trim());
                }
            }
        }
        return null;
    }
}
