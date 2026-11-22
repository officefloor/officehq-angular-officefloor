package db.migration;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import net.officefloor.hq.app.setting.SettingsRepository;
import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;

/**
 * A claim keeps the terms its due-by was fixed with (due_terms, business days), so a holiday added later can work its
 * due-by out again. Existing claims take the business days from their date to their due-by, over the sheet's holidays
 * as they stand now (0 when the due-by is not after the date; null when there is no due-by).
 */
public class V51__claim_due_terms extends BaseJavaMigration {

    @Override
    public void migrate(Context context) throws Exception {
        Connection c = context.getConnection();
        try (Statement s = c.createStatement()) {
            s.execute("ALTER TABLE claim ADD COLUMN due_terms INT");
        }
        Map<String, Set<LocalDate>> holidays = new HashMap<>();
        try (Statement s = c.createStatement();
                ResultSet rs = s.executeQuery("SELECT sheet_id, holiday_date FROM sheet_holiday")) {
            while (rs.next()) {
                holidays.computeIfAbsent(rs.getString(1), k -> new HashSet<>()).add(rs.getObject(2, LocalDate.class));
            }
        }
        try (Statement s = c.createStatement();
                ResultSet rs = s.executeQuery("SELECT id, sheet_id, claim_date, due_by FROM claim");
                PreparedStatement update = c.prepareStatement("UPDATE claim SET due_terms = ? WHERE id = ?")) {
            while (rs.next()) {
                LocalDate date = rs.getObject(3, LocalDate.class);
                LocalDate dueBy = rs.getObject(4, LocalDate.class);
                if (date == null || dueBy == null) {
                    continue;
                }
                update.setInt(1, SettingsRepository.businessDaysBetween(date, dueBy,
                        holidays.getOrDefault(rs.getString(2), Set.of())));
                update.setLong(2, rs.getLong(1));
                update.addBatch();
            }
            update.executeBatch();
        }
    }
}
