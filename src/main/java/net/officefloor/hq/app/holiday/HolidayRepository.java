package net.officefloor.hq.app.holiday;

import java.sql.Date;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Stores each sheet's holidays, and moves a due-by past them. */
@Repository
public class HolidayRepository {

    private final JdbcTemplate jdbc;

    public HolidayRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** The sheet's holidays, by date. */
    public List<LocalDate> list(String sheetId) {
        return jdbc.query("SELECT holiday_date FROM holiday WHERE sheet_id = ? ORDER BY holiday_date",
                (rs, i) -> rs.getDate(1).toLocalDate(), sheetId);
    }

    /** Adds the holiday; false (writing nothing) when the date is already on the sheet's list. */
    public boolean add(String sheetId, LocalDate date) {
        jdbc.queryForList("SELECT id FROM sheet WHERE id = ? FOR UPDATE", sheetId);
        Integer found = jdbc.queryForObject("SELECT COUNT(*) FROM holiday WHERE sheet_id = ? AND holiday_date = ?",
                Integer.class, sheetId, Date.valueOf(date));
        if (found != null && found > 0) return false;
        jdbc.update("INSERT INTO holiday (sheet_id, holiday_date) VALUES (?, ?)", sheetId, Date.valueOf(date));
        return true;
    }

    /** The due-by for a claim dated {@code date} with {@code terms} days: date plus terms, moved past any holiday. */
    public LocalDate dueBy(String sheetId, LocalDate date, int terms) {
        Set<LocalDate> holidays = new HashSet<>(list(sheetId));
        LocalDate due = date.plusDays(terms);
        while (holidays.contains(due)) {
            due = due.plusDays(1);
        }
        return due;
    }
}
