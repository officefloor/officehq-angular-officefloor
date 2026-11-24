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

import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;

import net.officefloor.hq.app.claim.BusinessDays;

/**
 * Each claim keeps the terms (in business days) its due-by was fixed with, so the due-by can be
 * worked out again when a holiday is added. Existing claims take the business days from their date
 * to their due-by over the sheet's holidays as they stand.
 */
public class V58__claim_terms extends BaseJavaMigration {

    @Override
    public void migrate(Context context) throws Exception {
        Connection c = context.getConnection();
        try (Statement s = c.createStatement()) {
            s.execute("ALTER TABLE claim ADD COLUMN terms_days INT NOT NULL DEFAULT 0");
        }
        Map<String, Set<LocalDate>> holidays = new HashMap<>();
        try (PreparedStatement ps = c.prepareStatement("SELECT sheet_id, holiday_date FROM sheet_holiday");
                ResultSet rs = ps.executeQuery()) {
            while (rs.next())
                holidays.computeIfAbsent(rs.getString(1), k -> new HashSet<>()).add(rs.getDate(2).toLocalDate());
        }
        try (PreparedStatement ps = c.prepareStatement("SELECT id, sheet_id, claim_date, due_by FROM claim");
                ResultSet rs = ps.executeQuery();
                PreparedStatement up = c.prepareStatement("UPDATE claim SET terms_days = ? WHERE id = ?")) {
            while (rs.next()) {
                Set<LocalDate> hs = holidays.getOrDefault(rs.getString(2), Set.of());
                LocalDate date = rs.getDate(3).toLocalDate();
                LocalDate due = rs.getDate(4).toLocalDate();
                int n = 0;
                for (LocalDate d = date.plusDays(1); !d.isAfter(due); d = d.plusDays(1))
                    if (BusinessDays.isBusinessDay(d, hs)) n++;
                if (n == 0) continue;
                up.setInt(1, n);
                up.setLong(2, rs.getLong(1));
                up.addBatch();
            }
            up.executeBatch();
        }
    }
}
