package net.officefloor.hq.app.period;

import java.math.BigDecimal;
import java.sql.Date;
import java.time.LocalDate;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Keeps each sheet's last rollover: what it generated and set, so it can be undone. */
@Repository
public class RolloverLog {

    /** The last rollover of a sheet: its fiscal year, who made it and on which sheet-today. */
    public record Entry(int year, String by, LocalDate on, boolean carried) {
    }

    /** An opening balance a rollover added. */
    public record Opening(String period, long personId, BigDecimal amount) {
    }

    private final JdbcTemplate jdbc;

    public RolloverLog(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** Record a rollover as the sheet's last, replacing any earlier one. */
    public void record(String sheetId, int year, String by, LocalDate on, boolean carried, List<String> made,
            List<Opening> openings) {
        clear(sheetId);
        jdbc.update("INSERT INTO rollover_log (sheet_id, fiscal_year, made_by, made_on, carried) VALUES (?, ?, ?, ?, ?)",
                sheetId, year, by, Date.valueOf(on), carried);
        if (carried)
            jdbc.update("INSERT INTO rolled_over_year (sheet_id, fiscal_year) VALUES (?, ?)", sheetId, year);
        for (String name : made)
            jdbc.update("INSERT INTO rollover_log_period (sheet_id, period_name) VALUES (?, ?)", sheetId, name);
        for (Opening o : openings)
            jdbc.update("INSERT INTO rollover_log_opening (sheet_id, period_name, person_id, amount) VALUES (?, ?, ?, ?)",
                    sheetId, o.period(), o.personId(), o.amount());
    }

    /** The sheet's last rollover still undoable, or null. */
    public Entry last(String sheetId) {
        List<Entry> found = jdbc.query("SELECT fiscal_year, made_by, made_on, carried FROM rollover_log WHERE sheet_id = ?",
                (rs, n) -> new Entry(rs.getInt(1), rs.getString(2), rs.getDate(3).toLocalDate(), rs.getBoolean(4)),
                sheetId);
        return found.isEmpty() ? null : found.get(0);
    }

    /** The periods the sheet's last rollover generated. */
    public List<String> periods(String sheetId) {
        return jdbc.query("SELECT period_name FROM rollover_log_period WHERE sheet_id = ? ORDER BY period_name",
                (rs, n) -> rs.getString(1), sheetId);
    }

    /** The opening balances the sheet's last rollover added. */
    public List<Opening> openings(String sheetId) {
        return jdbc.query("SELECT period_name, person_id, amount FROM rollover_log_opening WHERE sheet_id = ?",
                (rs, n) -> new Opening(rs.getString(1), rs.getLong(2), rs.getBigDecimal(3)), sheetId);
    }

    /** Whether this fiscal year has been rolled over (and its open figures carried). */
    public boolean carried(String sheetId, int year) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM rolled_over_year WHERE sheet_id = ? AND fiscal_year = ?",
                Integer.class, sheetId, year);
        return n != null && n > 0;
    }

    /** Undo the sheet's last rollover's record: forget it and, when it carried its year, that carry too. */
    public void undo(String sheetId, Entry last) {
        if (last.carried())
            jdbc.update("DELETE FROM rolled_over_year WHERE sheet_id = ? AND fiscal_year = ?", sheetId, last.year());
        clear(sheetId);
    }

    /** The fiscal years of the sheet that have been rolled over. */
    public java.util.Set<Integer> rolledOver(String sheetId) {
        return new java.util.HashSet<>(jdbc.query("SELECT fiscal_year FROM rolled_over_year WHERE sheet_id = ?",
                (rs, n) -> rs.getInt(1), sheetId));
    }

    /** Forget the sheet's last rollover. */
    public void clear(String sheetId) {
        jdbc.update("DELETE FROM rollover_log WHERE sheet_id = ?", sheetId);
    }
}
