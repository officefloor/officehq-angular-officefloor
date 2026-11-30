package db.migration;

import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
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

import net.officefloor.hq.app.settings.SettingsRepository;

/**
 * Terms now count business days. Every claim already on a sheet has its due-by worked out again: the terms-th
 * business day after its date, skipping Saturdays, Sundays and the holidays on the sheet now, with the terms it was
 * fixed with. Those terms are recovered from the stored due-by: the days from the claim's date to its due-by, less
 * the run of holidays the due-by was moved past.
 */
public class V52__claim_due_by_business_days extends BaseJavaMigration {

    private record Row(long id, String sheetId, LocalDate date, LocalDate dueBy) {
    }

    @Override
    public void migrate(Context context) throws Exception {
        Connection con = context.getConnection();
        Map<String, Set<String>> holidays = new HashMap<>();
        try (PreparedStatement ps = con.prepareStatement("SELECT sheet_id, holiday_date FROM sheet_holiday");
                ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                holidays.computeIfAbsent(rs.getString(1), k -> new HashSet<>())
                        .add(rs.getDate(2).toLocalDate().toString());
            }
        }
        List<Row> rows = new ArrayList<>();
        try (PreparedStatement ps = con.prepareStatement("SELECT id, sheet_id, claim_date, due_by FROM claim");
                ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                rows.add(new Row(rs.getLong(1), rs.getString(2), rs.getDate(3).toLocalDate(),
                        rs.getDate(4).toLocalDate()));
            }
        }
        try (PreparedStatement ps = con.prepareStatement("UPDATE claim SET due_by = ? WHERE id = ?")) {
            for (Row r : rows) {
                Set<String> sheetHolidays = holidays.getOrDefault(r.sheetId(), Set.of());
                LocalDate unmoved = r.dueBy();
                while (unmoved.isAfter(r.date()) && sheetHolidays.contains(unmoved.minusDays(1).toString())) {
                    unmoved = unmoved.minusDays(1);
                }
                int terms = (int) Math.max(0, ChronoUnit.DAYS.between(r.date(), unmoved));
                ps.setDate(1, Date.valueOf(SettingsRepository.businessDaysAfter(sheetHolidays, r.date(), terms)));
                ps.setLong(2, r.id());
                ps.addBatch();
            }
            ps.executeBatch();
        }
    }
}
