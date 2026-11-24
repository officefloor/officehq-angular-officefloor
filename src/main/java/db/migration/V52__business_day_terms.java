package db.migration;

import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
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
 * Terms count business days: every claim's due-by is re-fixed as the terms-th business day after
 * its date (skipping Saturdays, Sundays and the sheet's holidays as they stand now), each with the
 * terms it was fixed with. Those terms are the ones in force on the claim's date (the person's own,
 * else their grade's, else the sheet's) when they reproduce the stored due-by under the old rule
 * (date plus terms, moved past holidays); otherwise the days between the date and the stored due-by.
 */
public class V52__business_day_terms extends BaseJavaMigration {

    private record Row(long id, String sheet, long person, LocalDate date, LocalDate dueBy) {
    }

    @Override
    public void migrate(Context context) throws Exception {
        Connection c = context.getConnection();
        List<Row> rows = new ArrayList<>();
        try (PreparedStatement ps = c.prepareStatement("SELECT id, sheet_id, person_id, claim_date, due_by FROM claim");
                ResultSet rs = ps.executeQuery()) {
            while (rs.next())
                rows.add(new Row(rs.getLong(1), rs.getString(2), rs.getLong(3), rs.getDate(4).toLocalDate(),
                        rs.getDate(5).toLocalDate()));
        }
        Map<String, Set<LocalDate>> holidays = new HashMap<>();
        try (PreparedStatement ps = c.prepareStatement("SELECT sheet_id, holiday_date FROM sheet_holiday");
                ResultSet rs = ps.executeQuery()) {
            while (rs.next())
                holidays.computeIfAbsent(rs.getString(1), k -> new HashSet<>()).add(rs.getDate(2).toLocalDate());
        }
        try (PreparedStatement up = c.prepareStatement("UPDATE claim SET due_by = ? WHERE id = ?")) {
            for (Row r : rows) {
                Set<LocalDate> hs = holidays.getOrDefault(r.sheet(), Set.of());
                int terms = termsFixedWith(c, r, hs);
                LocalDate due = BusinessDays.after(r.date(), terms, hs);
                if (!due.equals(r.dueBy())) {
                    up.setDate(1, Date.valueOf(due));
                    up.setLong(2, r.id());
                    up.addBatch();
                }
            }
            up.executeBatch();
        }
    }

    private static int termsFixedWith(Connection c, Row r, Set<LocalDate> holidays) throws SQLException {
        int inForce = termsInForce(c, r.sheet(), r.person(), r.date());
        LocalDate old = r.date().plusDays(inForce);
        while (holidays.contains(old)) old = old.plusDays(1);
        if (old.equals(r.dueBy())) return inForce;
        return (int) Math.max(0, ChronoUnit.DAYS.between(r.date(), r.dueBy()));
    }

    private static int termsInForce(Connection c, String sheet, long person, LocalDate date) throws SQLException {
        Integer own = firstInt(c, "SELECT terms_days FROM person WHERE sheet_id = ? AND id = ?", sheet, person);
        if (own != null) return own;
        String grade = firstString(c, "SELECT grade FROM person_grade WHERE sheet_id = ? AND person_id = ?"
                + " AND (from_date IS NULL OR from_date <= ?) ORDER BY from_date DESC NULLS LAST FETCH FIRST 1 ROW ONLY",
                sheet, person, Date.valueOf(date));
        if (grade == null) grade = firstString(c, "SELECT grade FROM person WHERE sheet_id = ? AND id = ?", sheet, person);
        Integer g = firstInt(c, "SELECT amount FROM setting_value WHERE sheet_id = ? AND setting_key = ?"
                + " AND from_date <= ? ORDER BY from_date DESC FETCH FIRST 1 ROW ONLY", sheet, "terms-" + grade, Date.valueOf(date));
        if (g != null) return g;
        Integer s = firstInt(c, "SELECT amount FROM setting_value WHERE sheet_id = ? AND setting_key = 'terms'"
                + " AND from_date <= ? ORDER BY from_date DESC FETCH FIRST 1 ROW ONLY", sheet, Date.valueOf(date));
        return s == null ? 14 : s;
    }

    private static Integer firstInt(Connection c, String sql, Object... args) throws SQLException {
        Object v = first(c, sql, args);
        return v == null ? null : ((Number) v).intValue();
    }

    private static String firstString(Connection c, String sql, Object... args) throws SQLException {
        Object v = first(c, sql, args);
        return v == null ? null : v.toString();
    }

    private static Object first(Connection c, String sql, Object... args) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            for (int i = 0; i < args.length; i++) ps.setObject(i + 1, args[i]);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getObject(1) : null;
            }
        }
    }
}
