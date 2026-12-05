package db.migration;

import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import net.officefloor.hq.app.holiday.HolidayRepository;
import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;

/**
 * Terms now count business days. Every claim already on a sheet has its due-by worked out again as the
 * terms-th business day after its date (skipping Saturdays, Sundays and the sheet's holidays as they are now),
 * with the terms it was fixed with: the calendar days from its date to its due-by, less the run of holidays its
 * due-by was moved past.
 */
public class V52__business_day_terms extends BaseJavaMigration {

    @Override
    public void migrate(Context context) throws Exception {
        var connection = context.getConnection();
        Map<String, Set<LocalDate>> holidays = new HashMap<>();
        try (Statement st = connection.createStatement();
                ResultSet rs = st.executeQuery("SELECT sheet_id, holiday_date FROM holiday")) {
            while (rs.next()) {
                holidays.computeIfAbsent(rs.getString(1), k -> new HashSet<>()).add(rs.getDate(2).toLocalDate());
            }
        }
        try (Statement st = connection.createStatement();
                ResultSet rs = st.executeQuery("SELECT id, sheet_id, claim_date, due_by FROM claim");
                PreparedStatement update = connection.prepareStatement("UPDATE claim SET due_by = ? WHERE id = ?")) {
            while (rs.next()) {
                Set<LocalDate> sheetHolidays = holidays.getOrDefault(rs.getString(2), Set.of());
                LocalDate date = rs.getDate(3).toLocalDate();
                LocalDate oldDue = rs.getDate(4).toLocalDate();
                LocalDate anchor = oldDue;
                while (anchor.isAfter(date) && sheetHolidays.contains(anchor.minusDays(1))) {
                    anchor = anchor.minusDays(1);
                }
                int terms = (int) Math.max(0, ChronoUnit.DAYS.between(date, anchor));
                LocalDate due = HolidayRepository.businessDaysAfter(date, terms, sheetHolidays);
                if (!due.equals(oldDue)) {
                    update.setDate(1, Date.valueOf(due));
                    update.setLong(2, rs.getLong(1));
                    update.executeUpdate();
                }
            }
        }
    }
}
