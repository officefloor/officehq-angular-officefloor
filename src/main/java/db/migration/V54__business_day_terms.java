package db.migration;

import java.sql.Connection;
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
import net.officefloor.hq.app.sheet.SheetRepository;
import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;

/**
 * Terms count business days: a claim's due-by is the terms-th business day after its date, skipping Saturdays,
 * Sundays and the sheet's holidays. Every claim already on a sheet has its due-by worked out again this way, with the
 * terms it was fixed with (its stored due-by less its date, less the run of holidays just before the due-by it was
 * moved past) and the holidays on its sheet now. A claim with no stored due-by (none should remain) takes its date
 * plus the starting terms of 14.
 */
public class V54__business_day_terms extends BaseJavaMigration {

    private record Row(long id, String sheet, LocalDate date, LocalDate dueBy) {
    }

    @Override
    public void migrate(Context context) throws Exception {
        Connection c = context.getConnection();
        Map<String, Set<LocalDate>> holidays = new HashMap<>();
        try (Statement s = c.createStatement();
                ResultSet rs = s.executeQuery("SELECT sheet_id, holiday_date FROM holiday")) {
            while (rs.next()) {
                holidays.computeIfAbsent(rs.getString(1), k -> new HashSet<>()).add(rs.getDate(2).toLocalDate());
            }
        }
        List<Row> rows = new ArrayList<>();
        try (Statement s = c.createStatement();
                ResultSet rs = s.executeQuery("SELECT id, sheet_id, claim_date, due_by FROM claim")) {
            while (rs.next()) {
                Date due = rs.getDate(4);
                LocalDate date = rs.getDate(3).toLocalDate();
                rows.add(new Row(rs.getLong(1), rs.getString(2), date,
                        due != null ? due.toLocalDate() : date.plusDays(14)));
            }
        }
        try (PreparedStatement ps = c.prepareStatement("UPDATE claim SET due_by = ? WHERE id = ?")) {
            for (Row r : rows) {
                Set<LocalDate> h = holidays.getOrDefault(r.sheet(), Set.of());
                LocalDate fixed = r.dueBy();
                while (fixed.minusDays(1).isAfter(r.date()) && h.contains(fixed.minusDays(1))) {
                    fixed = fixed.minusDays(1);
                }
                int terms = (int) Math.max(0, ChronoUnit.DAYS.between(r.date(), fixed));
                ps.setDate(1, Date.valueOf(SheetRepository.businessDaysAfter(r.date(), terms, h)));
                ps.setLong(2, r.id());
                ps.addBatch();
            }
            ps.executeBatch();
        }
    }
}
