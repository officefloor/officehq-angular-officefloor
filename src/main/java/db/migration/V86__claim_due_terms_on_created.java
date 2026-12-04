package db.migration;

import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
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
 * The terms that fix a claim's due-by are those in force on the day the claim was created (the sheet's today then,
 * the date of its first status-log line), not on the claim's date: the person's own terms, else those of the grade
 * they had that day, else the sheet's (14 when never set), each looked up on that day. Every claim on a sheet that is
 * not SETTLED or VOID and whose creation day is known has its terms and due-by worked out again this way (the
 * terms-th business day after its date, over the sheet's holidays as they are now).
 */
public class V86__claim_due_terms_on_created extends BaseJavaMigration {

    private static final int DEFAULT_TERMS = 14;

    private record Row(long id, String sheetId, long personId, LocalDate date, LocalDate created) {
    }

    @Override
    public void migrate(Context context) throws Exception {
        Connection c = context.getConnection();
        List<Row> rows = new ArrayList<>();
        try (PreparedStatement ps = c.prepareStatement("SELECT c.id, c.sheet_id, c.person_id, c.claim_date, "
                + "(SELECT MIN(l.log_date) FROM claim_log l WHERE l.claim_id = c.id AND l.sheet_id = c.sheet_id) "
                + "FROM claim c WHERE c.status NOT IN ('SETTLED', 'VOID')");
                ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                Date created = rs.getDate(5);
                if (created != null) {
                    rows.add(new Row(rs.getLong(1), rs.getString(2), rs.getLong(3), rs.getDate(4).toLocalDate(),
                            created.toLocalDate()));
                }
            }
        }
        Map<String, Set<LocalDate>> holidays = new HashMap<>();
        try (PreparedStatement update = c.prepareStatement("UPDATE claim SET due_terms = ?, due_by = ? WHERE id = ?")) {
            for (Row row : rows) {
                int terms = termsOn(c, row);
                Set<LocalDate> days = holidays.computeIfAbsent(row.sheetId(), s -> holidaysOf(c, s));
                update.setInt(1, terms);
                update.setDate(2, Date.valueOf(HolidayStore.businessDaysAfter(row.date(), terms, days)));
                update.setLong(3, row.id());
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
        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
        return days;
    }

    private static int termsOn(Connection c, Row row) throws SQLException {
        Date day = Date.valueOf(row.created());
        // the person's own terms dated on or before the day, else those from the beginning of time
        boolean datedFound = false;
        Integer own = null;
        try (PreparedStatement ps = c.prepareStatement("SELECT terms FROM person_terms_dated WHERE person_id = ? "
                + "AND sheet_id = ? AND from_date <= ? ORDER BY from_date DESC LIMIT 1")) {
            ps.setLong(1, row.personId());
            ps.setString(2, row.sheetId());
            ps.setDate(3, day);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    datedFound = true;
                    int t = rs.getInt(1);
                    own = rs.wasNull() ? null : t;
                }
            }
        }
        if (!datedFound) {
            try (PreparedStatement ps = c.prepareStatement("SELECT terms FROM person WHERE id = ? AND sheet_id = ?")) {
                ps.setLong(1, row.personId());
                ps.setString(2, row.sheetId());
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        int t = rs.getInt(1);
                        own = rs.wasNull() ? null : t;
                    }
                }
            }
        }
        if (own != null) {
            return own;
        }
        String grade = null;
        try (PreparedStatement ps = c.prepareStatement("SELECT grade FROM person_grade WHERE person_id = ? AND sheet_id = ? "
                + "AND (from_date IS NULL OR from_date <= ?) ORDER BY from_date DESC NULLS LAST, id DESC LIMIT 1")) {
            ps.setLong(1, row.personId());
            ps.setString(2, row.sheetId());
            ps.setDate(3, day);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    grade = rs.getString(1);
                }
            }
        }
        Integer t = grade == null ? null : settingOn(c, row.sheetId(), "terms-" + grade, row.created());
        if (t == null) {
            t = settingOn(c, row.sheetId(), "terms", row.created());
        }
        return t == null ? DEFAULT_TERMS : t;
    }

    private static Integer settingOn(Connection c, String sheetId, String key, LocalDate date) throws SQLException {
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
