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

import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;

import net.officefloor.hq.app.claim.BusinessDays;

/**
 * Terms now count business days. Every claim already stored takes as its due-by the terms-th business
 * day after its date (skipping Saturdays, Sundays and the holidays on its sheet now), with the terms it
 * was fixed with: the person's own terms, else those of the person's grade in force on the claim's
 * date, else the sheet's terms in force then (14 before any). Its history follows, as the due-by of a
 * claim never moves.
 */
public class V48__business_day_terms extends BaseJavaMigration {

    private record Row(long id, String sheetId, long personId, LocalDate date) {
    }

    @Override
    public void migrate(Context context) throws Exception {
        Connection con = context.getConnection();
        List<Row> rows = new ArrayList<>();
        try (PreparedStatement ps = con.prepareStatement("SELECT id, sheet_id, person_id, claim_date FROM claim");
                ResultSet rs = ps.executeQuery()) {
            while (rs.next()) rows.add(new Row(rs.getLong(1), rs.getString(2), rs.getLong(3), rs.getDate(4).toLocalDate()));
        }
        Map<String, Set<LocalDate>> holidays = new HashMap<>();
        try (PreparedStatement claim = con.prepareStatement("UPDATE claim SET due_by = ? WHERE id = ?");
                PreparedStatement history = con.prepareStatement("UPDATE claim_history SET due_by = ? WHERE claim_id = ?")) {
            for (Row row : rows) {
                Set<LocalDate> days = holidays.computeIfAbsent(row.sheetId(), id -> holidaysOf(con, id));
                LocalDate dueBy = BusinessDays.after(row.date(), terms(con, row), days);
                claim.setDate(1, Date.valueOf(dueBy));
                claim.setLong(2, row.id());
                claim.executeUpdate();
                history.setDate(1, Date.valueOf(dueBy));
                history.setLong(2, row.id());
                history.executeUpdate();
            }
        }
    }

    private static Set<LocalDate> holidaysOf(Connection con, String sheetId) {
        Set<LocalDate> out = new HashSet<>();
        try (PreparedStatement ps = con.prepareStatement("SELECT holiday_date FROM holiday WHERE sheet_id = ?")) {
            ps.setString(1, sheetId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) out.add(rs.getDate(1).toLocalDate());
            }
        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
        return out;
    }

    private static int terms(Connection con, Row row) throws SQLException {
        String own = first(con, "SELECT terms FROM person WHERE sheet_id = ? AND id = ?", row.sheetId(), row.personId());
        if (own != null && !own.isEmpty()) return Integer.parseInt(own);
        String grade = first(con, "SELECT grade FROM person_grade WHERE sheet_id = ? AND person_id = ?"
                + " AND (from_date IS NULL OR from_date <= ?) ORDER BY from_date DESC NULLS LAST FETCH FIRST 1 ROW ONLY",
                row.sheetId(), row.personId(), Date.valueOf(row.date()));
        if (grade != null) {
            String gradeTerms = settingOn(con, row.sheetId(), "terms-" + grade.trim(), row.date());
            if (gradeTerms != null && !gradeTerms.isEmpty()) return Integer.parseInt(gradeTerms);
        }
        String terms = settingOn(con, row.sheetId(), "terms", row.date());
        return terms == null || terms.isEmpty() ? 14 : Integer.parseInt(terms);
    }

    private static String settingOn(Connection con, String sheetId, String key, LocalDate date) throws SQLException {
        return first(con, "SELECT setting_value FROM sheet_setting_dated WHERE sheet_id = ? AND setting_key = ?"
                + " AND from_date <= ? ORDER BY from_date DESC FETCH FIRST 1 ROW ONLY", sheetId, key, Date.valueOf(date));
    }

    private static String first(Connection con, String sql, Object... args) throws SQLException {
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            for (int i = 0; i < args.length; i++) ps.setObject(i + 1, args[i]);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getString(1) : null;
            }
        }
    }
}
