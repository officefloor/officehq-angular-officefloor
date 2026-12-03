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

    /** The date itself when it is not one of the sheet's holidays, else the next day that is not. */
    public LocalDate pastHolidays(String sheetId, LocalDate date) {
        Set<LocalDate> holidays = new HashSet<>(jdbc.query(
                "SELECT holiday_date FROM holiday WHERE sheet_id = ? AND holiday_date >= ?",
                (rs, i) -> rs.getDate(1).toLocalDate(), sheetId, Date.valueOf(date)));
        LocalDate d = date;
        while (holidays.contains(d)) {
            d = d.plusDays(1);
        }
        return d;
    }
}
