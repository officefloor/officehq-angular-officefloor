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
import net.officefloor.hq.app.holiday.HolidayRepository;
import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;

/**
 * Terms count business days: a claim's due-by is the terms-th business day after its date, skipping
 * Saturdays, Sundays and the sheet's holidays. Every claim already on a sheet is re-worked this way with
 * the terms it was fixed with (its due-by less its date, less the days it was moved past holidays) and the
 * sheet's holidays as this change arrives.
 */
public class V45__claim_due_by_business_days extends BaseJavaMigration {

    private record Row(long id, String sheetId, LocalDate date, LocalDate dueBy) {
    }

    @Override
    public void migrate(Context context) throws Exception {
        var con = context.getConnection();
        Map<String, Set<LocalDate>> holidays = new HashMap<>();
        try (Statement st = con.createStatement();
                ResultSet rs = st.executeQuery("SELECT sheet_id, holiday_date FROM holiday")) {
            while (rs.next())
                holidays.computeIfAbsent(rs.getString(1), k -> new HashSet<>()).add(rs.getDate(2).toLocalDate());
        }
        List<Row> rows = new ArrayList<>();
        try (Statement st = con.createStatement();
                ResultSet rs = st.executeQuery("SELECT id, sheet_id, claim_date, due_by FROM claim WHERE due_by IS NOT NULL")) {
            while (rs.next())
                rows.add(new Row(rs.getLong(1), rs.getString(2), rs.getDate(3).toLocalDate(), rs.getDate(4).toLocalDate()));
        }
        try (PreparedStatement up = con.prepareStatement("UPDATE claim SET due_by = ? WHERE id = ?")) {
            for (Row r : rows) {
                Set<LocalDate> sheetHolidays = holidays.getOrDefault(r.sheetId(), Set.of());
                // Undo a move past holidays to recover the calendar due-by the terms gave.
                LocalDate calendar = r.dueBy();
                while (calendar.isAfter(r.date()) && sheetHolidays.contains(calendar.minusDays(1)))
                    calendar = calendar.minusDays(1);
                int terms = (int) Math.max(0, ChronoUnit.DAYS.between(r.date(), calendar));
                up.setDate(1, Date.valueOf(HolidayRepository.businessDaysAfter(sheetHolidays, r.date(), terms)));
                up.setLong(2, r.id());
                up.addBatch();
            }
            up.executeBatch();
        }
    }
}
