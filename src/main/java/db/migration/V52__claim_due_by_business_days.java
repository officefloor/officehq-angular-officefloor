package db.migration;

import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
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
import net.officefloor.hq.app.sheet.SheetStore;

/**
 * Terms count business days: a claim's due-by is the terms-th business day after its date, skipping Saturdays,
 * Sundays and the sheet's holidays. Every existing claim (and its as-of mirror) is re-fixed with the terms it was
 * fixed with and the sheet's holidays as they stand now. The terms a claim was fixed with are recovered from its
 * stored due-by: the days from its date to it, less the run of holidays it was moved past.
 */
public class V52__claim_due_by_business_days extends BaseJavaMigration {

    @Override
    public void migrate(Context context) throws Exception {
        refix(context, "PUBLIC");
        refix(context, "ASOF");
    }

    private static void refix(Context context, String schema) throws Exception {
        Map<String, Set<LocalDate>> holidays = new HashMap<>();
        try (Statement s = context.getConnection().createStatement();
                ResultSet rs = s.executeQuery("SELECT sheet_id, holiday_date FROM " + schema + ".sheet_holiday")) {
            while (rs.next()) {
                holidays.computeIfAbsent(rs.getString(1), k -> new HashSet<>()).add(rs.getDate(2).toLocalDate());
            }
        }
        record Row(String sheet, long id, LocalDate date, LocalDate dueBy) {
        }
        List<Row> rows = new ArrayList<>();
        try (Statement s = context.getConnection().createStatement();
                ResultSet rs = s.executeQuery("SELECT sheet_id, id, claim_date, due_by FROM " + schema
                        + ".claim WHERE due_by IS NOT NULL AND claim_date IS NOT NULL")) {
            while (rs.next()) {
                rows.add(new Row(rs.getString(1), rs.getLong(2), rs.getDate(3).toLocalDate(),
                        rs.getDate(4).toLocalDate()));
            }
        }
        try (PreparedStatement u = context.getConnection().prepareStatement(
                "UPDATE " + schema + ".claim SET due_by = ? WHERE sheet_id = ? AND id = ?")) {
            for (Row r : rows) {
                Set<LocalDate> h = holidays.getOrDefault(r.sheet(), Set.of());
                long terms = ChronoUnit.DAYS.between(r.date(), r.dueBy());
                while (terms > 0 && h.contains(r.date().plusDays(terms - 1))) {
                    terms--;
                }
                if (terms < 0) {
                    continue;
                }
                u.setDate(1, Date.valueOf(SheetStore.businessDays(h, r.date(), (int) terms)));
                u.setString(2, r.sheet());
                u.setLong(3, r.id());
                u.addBatch();
            }
            u.executeBatch();
        }
    }
}
