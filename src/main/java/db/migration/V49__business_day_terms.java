package db.migration;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.time.DayOfWeek;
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

/**
 * Terms now count business days. Every claim's due-by is worked out again as the terms-th business
 * day after its date (counting from the day after, skipping Saturdays, Sundays and the sheet's
 * holidays as they stand now), with the terms it was fixed with.
 *
 * <p>The terms a claim was fixed with are recovered from its stored due-by: the calendar due-by was
 * its date plus the terms, moved past any holidays. When a run of holidays before the stored due-by
 * makes that ambiguous, the terms the claim's person would get on its date are preferred if they fit;
 * otherwise the stored due-by is taken as unmoved. A claim without a due-by takes the sheet's terms in
 * force on its date.
 */
public class V49__business_day_terms extends BaseJavaMigration {

    private record Setting(LocalDate from, String value) {
    }

    @Override
    public void migrate(Context context) throws Exception {
        Connection c = context.getConnection();

        Map<String, Set<LocalDate>> holidays = new HashMap<>();
        try (PreparedStatement ps = c.prepareStatement("SELECT sheet_id, holiday FROM sheet_holiday");
                ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                holidays.computeIfAbsent(rs.getString(1), k -> new HashSet<>()).add(rs.getDate(2).toLocalDate());
            }
        }

        Map<String, Map<String, List<Setting>>> settings = new HashMap<>();
        try (PreparedStatement ps = c.prepareStatement(
                "SELECT sheet_id, setting_key, from_date, setting_value FROM sheet_setting"
                        + " WHERE setting_key IN ('terms', 'terms-A', 'terms-B', 'terms-C')");
                ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                java.sql.Date from = rs.getDate(3);
                settings.computeIfAbsent(rs.getString(1), k -> new HashMap<>())
                        .computeIfAbsent(rs.getString(2), k -> new ArrayList<>())
                        .add(new Setting(from == null ? null : from.toLocalDate(), rs.getString(4)));
            }
        }

        Map<Long, Integer> personTerms = new HashMap<>();
        try (PreparedStatement ps = c.prepareStatement("SELECT id, terms FROM person");
                ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                int t = rs.getInt(2);
                if (!rs.wasNull()) {
                    personTerms.put(rs.getLong(1), t);
                }
            }
        }

        Map<Long, List<Setting>> grades = new HashMap<>();
        try (PreparedStatement ps = c.prepareStatement("SELECT person_id, from_date, grade FROM person_grade");
                ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                java.sql.Date from = rs.getDate(2);
                grades.computeIfAbsent(rs.getLong(1), k -> new ArrayList<>())
                        .add(new Setting(from == null ? null : from.toLocalDate(), rs.getString(3)));
            }
        }

        Map<Long, LocalDate> updates = new HashMap<>();
        try (PreparedStatement ps = c.prepareStatement("SELECT id, sheet_id, person_id, claim_date, due_by FROM claim");
                ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                long id = rs.getLong(1);
                String sheetId = rs.getString(2);
                long personId = rs.getLong(3);
                LocalDate date = rs.getDate(4).toLocalDate();
                java.sql.Date storedDue = rs.getDate(5);
                Set<LocalDate> sheetHolidays = holidays.getOrDefault(sheetId, Set.of());
                Map<String, List<Setting>> sheetSettings = settings.getOrDefault(sheetId, Map.of());

                int terms;
                if (storedDue == null) {
                    terms = sheetTerms(sheetSettings, date);
                } else {
                    LocalDate due = storedDue.toLocalDate();
                    int calendar = (int) ChronoUnit.DAYS.between(date, due);
                    Integer expected = personTerms.get(personId);
                    if (expected == null) {
                        String grade = valueOn(grades.getOrDefault(personId, List.of()), date);
                        String own = grade == null ? null : valueOn(sheetSettings.getOrDefault("terms-" + grade, List.of()), date);
                        expected = own != null && !own.isBlank() ? Integer.valueOf(own.trim()) : sheetTerms(sheetSettings, date);
                    }
                    terms = Math.max(calendar, 0);
                    if (expected != calendar && expected >= 0 && expected < calendar) {
                        // fits when every day from date + expected up to the stored due-by is a holiday
                        boolean fits = true;
                        for (LocalDate d = date.plusDays(expected); d.isBefore(due); d = d.plusDays(1)) {
                            if (!sheetHolidays.contains(d)) {
                                fits = false;
                                break;
                            }
                        }
                        if (fits) {
                            terms = expected;
                        }
                    }
                }
                updates.put(id, businessDaysAfter(date, terms, sheetHolidays));
            }
        }

        try (PreparedStatement ps = c.prepareStatement("UPDATE claim SET due_by = ? WHERE id = ?")) {
            for (Map.Entry<Long, LocalDate> e : updates.entrySet()) {
                ps.setDate(1, java.sql.Date.valueOf(e.getValue()));
                ps.setLong(2, e.getKey());
                ps.addBatch();
            }
            ps.executeBatch();
        }
    }

    private static int sheetTerms(Map<String, List<Setting>> sheetSettings, LocalDate date) {
        String v = valueOn(sheetSettings.getOrDefault("terms", List.of()), date);
        return v == null || v.isBlank() ? 14 : Integer.parseInt(v.trim());
    }

    /** The value in force on {@code date}: the latest from-date on or before it (null: from the beginning). */
    private static String valueOn(List<Setting> values, LocalDate date) {
        Setting best = null;
        for (Setting v : values) {
            if (v.from() != null && v.from().isAfter(date)) {
                continue;
            }
            if (best == null || (v.from() != null && (best.from() == null || v.from().isAfter(best.from())))) {
                best = v;
            }
        }
        return best == null ? null : best.value();
    }

    private static LocalDate businessDaysAfter(LocalDate date, int days, Set<LocalDate> holidays) {
        LocalDate d = date;
        int left = days;
        while (left > 0) {
            d = d.plusDays(1);
            DayOfWeek dow = d.getDayOfWeek();
            if (dow != DayOfWeek.SATURDAY && dow != DayOfWeek.SUNDAY && !holidays.contains(d)) {
                left--;
            }
        }
        return d;
    }
}
