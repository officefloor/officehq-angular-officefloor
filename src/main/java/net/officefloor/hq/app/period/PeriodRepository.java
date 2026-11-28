package net.officefloor.hq.app.period;

import java.math.BigDecimal;
import java.sql.Date;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import net.officefloor.hq.app.sheet.InvalidSheetException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Stores each sheet's periods. */
@Repository
public class PeriodRepository {

    private final JdbcTemplate jdbc;

    public PeriodRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** The sheet's periods, earliest first. */
    public List<PeriodResponse> list(String sheetId) {
        return jdbc.query("SELECT " + COLUMNS + " FROM period WHERE sheet_id = ? ORDER BY from_date", PeriodRepository::row,
                sheetId);
    }

    private static final String COLUMNS = "name, from_date, to_date, closed, closed_total";

    private static PeriodResponse row(ResultSet rs, int n) throws SQLException {
        BigDecimal total = rs.getBigDecimal(5);
        return new PeriodResponse(rs.getString(1), rs.getDate(2).toLocalDate().toString(),
                rs.getDate(3).toLocalDate().toString(), rs.getBoolean(4),
                total == null ? null : total.setScale(2).toPlainString());
    }

    /** The sheet's period of this name, or null. */
    public PeriodResponse find(String sheetId, String name) {
        List<PeriodResponse> found = jdbc.query("SELECT " + COLUMNS + " FROM period WHERE sheet_id = ? AND name = ?",
                PeriodRepository::row, sheetId, name);
        return found.isEmpty() ? null : found.get(0);
    }

    /** Mark the period closed, keeping its due-total then. */
    public void close(String sheetId, String name, BigDecimal total) {
        jdbc.update("UPDATE period SET closed = TRUE, closed_total = ? WHERE sheet_id = ? AND name = ?",
                total, sheetId, name);
    }

    /** Mark the period open again: its due-total is live, no longer fixed. */
    public void reopen(String sheetId, String name) {
        jdbc.update("UPDATE period SET closed = FALSE, closed_total = NULL WHERE sheet_id = ? AND name = ?",
                sheetId, name);
    }

    /**
     * Refuse a change to a claim dated inside a closed period of the sheet. Holds the sheet's row first,
     * so a close and a claim change on the sheet never interleave.
     */
    public void requireOpen(String sheetId, LocalDate... dates) throws InvalidSheetException {
        lockSheet(sheetId);
        for (LocalDate date : dates) {
            if (date == null) continue;
            List<String> found = jdbc.query(
                    "SELECT name FROM period WHERE sheet_id = ? AND closed AND from_date <= ? AND to_date >= ? LIMIT 1",
                    (rs, n) -> rs.getString(1), sheetId, Date.valueOf(date), Date.valueOf(date));
            if (!found.isEmpty())
                throw new InvalidSheetException(
                        "Period " + found.get(0) + " is closed: claims dated " + date + " cannot be changed.");
        }
    }

    /** Hold the sheet's row until the transaction ends, so two period checks on a sheet never interleave. */
    public void lockSheet(String sheetId) {
        jdbc.query("SELECT id FROM sheet WHERE id = ? FOR UPDATE", (rs, n) -> rs.getString(1), sheetId);
    }

    /** The name of the sheet's period whose dates contain this date, or null when none does. */
    public String containing(String sheetId, LocalDate date) {
        List<String> found = jdbc.query(
                "SELECT name FROM period WHERE sheet_id = ? AND from_date <= ? AND to_date >= ? ORDER BY from_date LIMIT 1",
                (rs, n) -> rs.getString(1), sheetId, Date.valueOf(date), Date.valueOf(date));
        return found.isEmpty() ? null : found.get(0);
    }

    /** Whether the sheet has a period of this name. */
    public boolean nameTaken(String sheetId, String name) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM period WHERE sheet_id = ? AND name = ?",
                Integer.class, sheetId, name);
        return n != null && n > 0;
    }

    /** The name of a period of the sheet sharing a day with from..to (inclusive), or null when none does. */
    public String overlapping(String sheetId, LocalDate from, LocalDate to) {
        List<String> found = jdbc.query(
                "SELECT name FROM period WHERE sheet_id = ? AND from_date <= ? AND to_date >= ? ORDER BY from_date LIMIT 1",
                (rs, n) -> rs.getString(1), sheetId, Date.valueOf(to), Date.valueOf(from));
        return found.isEmpty() ? null : found.get(0);
    }

    public void add(String sheetId, String name, LocalDate from, LocalDate to) {
        jdbc.update("INSERT INTO period (sheet_id, name, from_date, to_date) VALUES (?, ?, ?, ?)",
                sheetId, name, Date.valueOf(from), Date.valueOf(to));
    }
}
