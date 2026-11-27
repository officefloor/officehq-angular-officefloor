package net.officefloor.hq.app.period;

import java.sql.Date;
import java.time.LocalDate;
import java.util.List;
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
        return jdbc.query("SELECT name, from_date, to_date FROM period WHERE sheet_id = ? ORDER BY from_date",
                (rs, n) -> new PeriodResponse(rs.getString(1), rs.getDate(2).toLocalDate().toString(),
                        rs.getDate(3).toLocalDate().toString()),
                sheetId);
    }

    /** Hold the sheet's row until the transaction ends, so two period checks on a sheet never interleave. */
    public void lockSheet(String sheetId) {
        jdbc.query("SELECT id FROM sheet WHERE id = ? FOR UPDATE", (rs, n) -> rs.getString(1), sheetId);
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
