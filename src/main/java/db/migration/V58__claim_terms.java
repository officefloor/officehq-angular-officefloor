package db.migration;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import net.officefloor.hq.app.holiday.HolidayRepository;
import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;

/**
 * Each claim keeps the terms (business days) its due-by was fixed with, so adding a holiday can work its due-by
 * out again. A claim already on a sheet is given the business days from its date to its due-by (skipping
 * Saturdays, Sundays and the sheet's holidays as they are now): the terms its due-by stands for.
 */
public class V58__claim_terms extends BaseJavaMigration {

    @Override
    public void migrate(Context context) throws Exception {
        var connection = context.getConnection();
        try (Statement st = connection.createStatement()) {
            st.execute("ALTER TABLE claim ADD COLUMN terms INT DEFAULT 0 NOT NULL");
        }
        Map<String, Set<LocalDate>> holidays = new HashMap<>();
        try (Statement st = connection.createStatement();
                ResultSet rs = st.executeQuery("SELECT sheet_id, holiday_date FROM holiday")) {
            while (rs.next()) {
                holidays.computeIfAbsent(rs.getString(1), k -> new HashSet<>()).add(rs.getDate(2).toLocalDate());
            }
        }
        try (Statement st = connection.createStatement();
                ResultSet rs = st.executeQuery("SELECT id, sheet_id, claim_date, due_by FROM claim");
                PreparedStatement update = connection.prepareStatement("UPDATE claim SET terms = ? WHERE id = ?")) {
            while (rs.next()) {
                Set<LocalDate> sheetHolidays = holidays.getOrDefault(rs.getString(2), Set.of());
                LocalDate day = rs.getDate(3).toLocalDate();
                LocalDate due = rs.getDate(4).toLocalDate();
                int terms = 0;
                while (day.isBefore(due)) {
                    day = day.plusDays(1);
                    if (HolidayRepository.isBusinessDay(day, sheetHolidays)) terms++;
                }
                if (terms != 0) {
                    update.setInt(1, terms);
                    update.setLong(2, rs.getLong(1));
                    update.executeUpdate();
                }
            }
        }
    }
}
