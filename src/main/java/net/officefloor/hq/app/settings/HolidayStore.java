package net.officefloor.hq.app.settings;

import java.sql.Date;
import java.time.LocalDate;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Persists each sheet's list of holidays. */
@Repository
public class HolidayStore {

    private final JdbcTemplate jdbc;

    public HolidayStore(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** The sheet's holidays (yyyy-mm-dd), in date order. */
    public List<String> list(String sheetId) {
        return jdbc.queryForList("SELECT holiday_date FROM sheet_holiday WHERE sheet_id = ? ORDER BY holiday_date",
                Date.class, sheetId).stream().map(d -> d.toLocalDate().toString()).toList();
    }

    /** Add a holiday; false when the date is already on the sheet's list. */
    public synchronized boolean add(String sheetId, LocalDate date, String user) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM sheet_holiday WHERE sheet_id = ? AND holiday_date = ?",
                Integer.class, sheetId, Date.valueOf(date));
        if (n != null && n > 0) return false;
        jdbc.update("INSERT INTO sheet_holiday (sheet_id, holiday_date, added_by) VALUES (?, ?, ?)",
                sheetId, Date.valueOf(date), user);
        return true;
    }
}
