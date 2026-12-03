package net.officefloor.hq.app.holiday;

import java.sql.Date;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

/** The stored holidays: per sheet, each date at most once; listed by date. */
@Service
public class HolidayStore {

    private final JdbcTemplate jdbc;

    public HolidayStore(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public List<Holiday> list(String sheetId) {
        return jdbc.query("SELECT holiday_date FROM holiday WHERE sheet_id = ? ORDER BY holiday_date",
                (rs, i) -> new Holiday(rs.getDate(1).toLocalDate().toString()), sheetId);
    }

    /** Add a holiday; refused (nothing written) when the date is already on the sheet's list. */
    public Holiday add(String sheetId, LocalDate date) throws InvalidSheetRequestException {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM holiday WHERE sheet_id = ? AND holiday_date = ?",
                Integer.class, sheetId, Date.valueOf(date));
        if (n != null && n > 0) {
            throw new InvalidSheetRequestException(date + " is already a holiday.");
        }
        jdbc.update("INSERT INTO holiday (sheet_id, holiday_date) VALUES (?, ?)", sheetId, Date.valueOf(date));
        return new Holiday(date.toString());
    }

    /**
     * The terms-th business day after the date: counting forward from the day after it, skipping every
     * Saturday, Sunday and holiday on the sheet (as they are now). Terms of 0 is the date itself.
     */
    public LocalDate businessDaysAfter(String sheetId, LocalDate date, int terms) {
        if (terms <= 0) {
            return date;
        }
        Set<LocalDate> holidays = new HashSet<>(jdbc.query(
                "SELECT holiday_date FROM holiday WHERE sheet_id = ? AND holiday_date > ?",
                (rs, i) -> rs.getDate(1).toLocalDate(), sheetId, Date.valueOf(date)));
        return businessDaysAfter(date, terms, holidays);
    }

    /** The terms-th day after the date that is neither a weekend day nor one of the holidays. */
    public static LocalDate businessDaysAfter(LocalDate date, int terms, Set<LocalDate> holidays) {
        LocalDate d = date;
        int counted = 0;
        while (counted < terms) {
            d = d.plusDays(1);
            java.time.DayOfWeek w = d.getDayOfWeek();
            if (w != java.time.DayOfWeek.SATURDAY && w != java.time.DayOfWeek.SUNDAY && !holidays.contains(d)) {
                counted++;
            }
        }
        return d;
    }
}
