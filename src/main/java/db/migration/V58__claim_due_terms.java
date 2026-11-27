package db.migration;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;

/**
 * A claim keeps the terms (business days) its due-by was fixed with, so the due-by can be worked out again from
 * its date when a holiday is added. Existing claims recover them from their stored due-by: the business days
 * (skipping Saturdays, Sundays and the sheet's holidays) after the claim's date up to and including it.
 */
public class V58__claim_due_terms extends BaseJavaMigration {

    @Override
    public void migrate(Context context) throws Exception {
        try (Statement s = context.getConnection().createStatement()) {
            s.execute("ALTER TABLE claim ADD COLUMN due_terms INT");
            s.execute("ALTER TABLE ASOF.claim ADD COLUMN due_terms INT");
        }
        backfill(context, "PUBLIC");
        backfill(context, "ASOF");
    }

    private static void backfill(Context context, String schema) throws Exception {
        Map<String, Set<LocalDate>> holidays = new HashMap<>();
        try (Statement s = context.getConnection().createStatement();
                ResultSet rs = s.executeQuery("SELECT sheet_id, holiday_date FROM " + schema + ".sheet_holiday")) {
            while (rs.next()) {
                holidays.computeIfAbsent(rs.getString(1), k -> new HashSet<>()).add(rs.getDate(2).toLocalDate());
            }
        }
        try (Statement s = context.getConnection().createStatement();
                ResultSet rs = s.executeQuery("SELECT sheet_id, id, claim_date, due_by FROM " + schema
                        + ".claim WHERE due_by IS NOT NULL AND claim_date IS NOT NULL");
                PreparedStatement u = context.getConnection().prepareStatement(
                        "UPDATE " + schema + ".claim SET due_terms = ? WHERE sheet_id = ? AND id = ?")) {
            while (rs.next()) {
                Set<LocalDate> h = holidays.getOrDefault(rs.getString(1), Set.of());
                LocalDate date = rs.getDate(3).toLocalDate();
                LocalDate dueBy = rs.getDate(4).toLocalDate();
                if (dueBy.isBefore(date)) {
                    continue;
                }
                int terms = 0;
                for (LocalDate d = date.plusDays(1); !d.isAfter(dueBy); d = d.plusDays(1)) {
                    DayOfWeek w = d.getDayOfWeek();
                    if (w != DayOfWeek.SATURDAY && w != DayOfWeek.SUNDAY && !h.contains(d)) {
                        terms++;
                    }
                }
                u.setInt(1, terms);
                u.setString(2, rs.getString(1));
                u.setLong(3, rs.getLong(2));
                u.addBatch();
            }
            u.executeBatch();
        }
    }
}
