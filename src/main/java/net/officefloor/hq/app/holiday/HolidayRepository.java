package net.officefloor.hq.app.holiday;

import java.sql.Date;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Stores each sheet's holidays. */
@Repository
public class HolidayRepository {

    private final JdbcTemplate jdbc;

    public HolidayRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** The sheet's holidays (yyyy-mm-dd), earliest first. */
    public List<String> list(String sheetId) {
        return jdbc.query("SELECT holiday_date FROM holiday WHERE sheet_id = ? ORDER BY holiday_date",
                (rs, n) -> rs.getDate(1).toLocalDate().toString(), sheetId);
    }

    public boolean has(String sheetId, LocalDate date) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM holiday WHERE sheet_id = ? AND holiday_date = ?",
                Integer.class, sheetId, Date.valueOf(date));
        return n != null && n > 0;
    }

    public void add(String sheetId, LocalDate date) {
        jdbc.update("INSERT INTO holiday (sheet_id, holiday_date) VALUES (?, ?)", sheetId, Date.valueOf(date));
    }

    /** The date itself when it is not a holiday on the sheet, else the next day that is not one. */
    public LocalDate nextWorkingDay(String sheetId, LocalDate date) {
        Set<LocalDate> holidays = new HashSet<>(jdbc.query(
                "SELECT holiday_date FROM holiday WHERE sheet_id = ? AND holiday_date >= ?",
                (rs, n) -> rs.getDate(1).toLocalDate(), sheetId, Date.valueOf(date)));
        LocalDate d = date;
        while (holidays.contains(d)) d = d.plusDays(1);
        return d;
    }

    /**
     * The {@code days}-th business day after {@code date}: counting forward from the day after it, skipping
     * every Saturday, Sunday and holiday on the sheet ({@code date} itself when {@code days} is not positive).
     */
    public LocalDate businessDaysAfter(String sheetId, LocalDate date, int days) {
        Set<LocalDate> holidays = new HashSet<>(jdbc.query(
                "SELECT holiday_date FROM holiday WHERE sheet_id = ? AND holiday_date > ?",
                (rs, n) -> rs.getDate(1).toLocalDate(), sheetId, Date.valueOf(date)));
        return businessDaysAfter(holidays, date, days);
    }

    /** The {@code days}-th day after {@code date} that is not a Saturday, Sunday or one of {@code holidays}. */
    public static LocalDate businessDaysAfter(Set<LocalDate> holidays, LocalDate date, int days) {
        LocalDate d = date;
        int left = days;
        while (left > 0) {
            d = d.plusDays(1);
            java.time.DayOfWeek w = d.getDayOfWeek();
            if (w != java.time.DayOfWeek.SATURDAY && w != java.time.DayOfWeek.SUNDAY && !holidays.contains(d)) left--;
        }
        return d;
    }

    /** The sheet's holidays. */
    public Set<LocalDate> all(String sheetId) {
        return new HashSet<>(jdbc.query("SELECT holiday_date FROM holiday WHERE sheet_id = ?",
                (rs, n) -> rs.getDate(1).toLocalDate(), sheetId));
    }

    /** How many days after {@code date}, up to and including {@code dueBy}, are not a Saturday, Sunday or one of {@code holidays}. */
    public static int businessDaysBetween(Set<LocalDate> holidays, LocalDate date, LocalDate dueBy) {
        int n = 0;
        for (LocalDate d = date.plusDays(1); !d.isAfter(dueBy); d = d.plusDays(1)) {
            java.time.DayOfWeek w = d.getDayOfWeek();
            if (w != java.time.DayOfWeek.SATURDAY && w != java.time.DayOfWeek.SUNDAY && !holidays.contains(d)) n++;
        }
        return n;
    }
}
