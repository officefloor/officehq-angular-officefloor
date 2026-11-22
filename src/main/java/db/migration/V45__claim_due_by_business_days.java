package db.migration;

import java.sql.Connection;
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
import net.officefloor.hq.app.setting.SettingsRepository;
import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;

/**
 * Terms now count business days: every claim's due-by becomes the terms-th business day after its date, skipping
 * Saturdays, Sundays and the sheet's holidays as they stand now. A claim keeps the terms it was fixed with: the days
 * from its date to its due-by, less any days it was moved on past holidays (a due-by the day after a run of holidays
 * that reaches back to the end of its terms).
 */
public class V45__claim_due_by_business_days extends BaseJavaMigration {

    private record Row(long id, String sheetId, LocalDate date, LocalDate dueBy) {
    }

    @Override
    public void migrate(Context context) throws Exception {
        Connection c = context.getConnection();
        Map<String, Set<LocalDate>> holidays = new HashMap<>();
        try (Statement s = c.createStatement();
                ResultSet rs = s.executeQuery("SELECT sheet_id, holiday_date FROM sheet_holiday")) {
            while (rs.next()) {
                holidays.computeIfAbsent(rs.getString(1), k -> new HashSet<>()).add(rs.getObject(2, LocalDate.class));
            }
        }
        List<Row> rows = new ArrayList<>();
        try (Statement s = c.createStatement();
                ResultSet rs = s.executeQuery("SELECT id, sheet_id, claim_date, due_by FROM claim")) {
            while (rs.next()) {
                rows.add(new Row(rs.getLong(1), rs.getString(2), rs.getObject(3, LocalDate.class),
                        rs.getObject(4, LocalDate.class)));
            }
        }
        try (PreparedStatement update = c.prepareStatement("UPDATE claim SET due_by = ? WHERE id = ?")) {
            for (Row r : rows) {
                if (r.date() == null || r.dueBy() == null) {
                    continue;
                }
                Set<LocalDate> off = holidays.getOrDefault(r.sheetId(), Set.of());
                // Undo a move past holidays: the due-by was the first day not a holiday on or after date + terms.
                LocalDate fixed = r.dueBy();
                while (fixed.minusDays(1).isAfter(r.date()) && off.contains(fixed.minusDays(1))) {
                    fixed = fixed.minusDays(1);
                }
                int terms = (int) Math.max(0, ChronoUnit.DAYS.between(r.date(), fixed));
                LocalDate due = SettingsRepository.businessDaysAfter(r.date(), terms, off);
                if (!due.equals(r.dueBy())) {
                    update.setObject(1, due);
                    update.setLong(2, r.id());
                    update.addBatch();
                }
            }
            update.executeBatch();
        }
    }
}
