package net.officefloor.hq.app.holiday;

import java.time.LocalDate;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Data access for the holidays on a sheet. */
@Repository
public class HolidayRepository {

    private final JdbcTemplate jdbc;

    public HolidayRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** Whether the sheet has been loaded (and so exists). */
    public boolean sheetExists(String sheetId) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM sheet WHERE id = ?", Integer.class, sheetId);
        return n != null && n > 0;
    }

    /** The holidays on the sheet, earliest first. */
    public List<LocalDate> list(String sheetId) {
        return jdbc.query("SELECT holiday_date FROM holiday WHERE sheet_id = ? ORDER BY holiday_date",
                (rs, n) -> rs.getDate(1).toLocalDate(), sheetId);
    }

    /** The holidays on the sheet as they stood at the end of the last change made while its today was on or before the date. */
    public List<LocalDate> listAsOf(String sheetId, LocalDate date) {
        return jdbc.query("SELECT holiday_date FROM holiday WHERE sheet_id = ? AND added_on <= ? ORDER BY holiday_date",
                (rs, n) -> rs.getDate(1).toLocalDate(), sheetId, java.sql.Date.valueOf(date));
    }

    public boolean exists(String sheetId, LocalDate date) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM holiday WHERE sheet_id = ? AND holiday_date = ?",
                Integer.class, sheetId, java.sql.Date.valueOf(date));
        return n != null && n > 0;
    }

    /** Adds the holiday, made on the sheet's today. */
    public void add(String sheetId, LocalDate date, String by) {
        jdbc.update("INSERT INTO holiday (sheet_id, holiday_date, added_by, added_on) SELECT ?, ?, ?, today FROM sheet WHERE id = ?",
                sheetId, java.sql.Date.valueOf(date), by, sheetId);
    }
}
