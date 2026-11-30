package net.officefloor.hq.app.period;

import java.sql.Date;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

/** Stores the periods of each sheet. */
@Repository
public class PeriodRepository {

    private static final RowMapper<PeriodResponse> ROW = (rs, n) -> new PeriodResponse(rs.getString("name"),
            rs.getDate("from_date").toLocalDate().toString(), rs.getDate("to_date").toLocalDate().toString());

    private final JdbcTemplate jdbc;

    public PeriodRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** The sheet's periods, by from-date. */
    public List<PeriodResponse> list(String sheetId) {
        return jdbc.query("SELECT name, from_date, to_date FROM period WHERE sheet_id = ? ORDER BY from_date, id",
                ROW, sheetId);
    }

    /** Lock the sheet's row so that periods are added to it one at a time. */
    public void lockSheet(String sheetId) {
        jdbc.queryForList("SELECT id FROM sheet WHERE id = ? FOR UPDATE", String.class, sheetId);
    }

    public boolean nameTaken(String sheetId, String name) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM period WHERE sheet_id = ? AND name_key = ?",
                Integer.class, sheetId, name.toLowerCase(Locale.ROOT));
        return n != null && n > 0;
    }

    /** The name of a period on the sheet that shares a day with from..to, or null. */
    public String overlapping(String sheetId, LocalDate from, LocalDate to) {
        List<String> found = jdbc.queryForList("SELECT name FROM period WHERE sheet_id = ? "
                + "AND from_date <= ? AND to_date >= ? ORDER BY from_date LIMIT 1", String.class,
                sheetId, Date.valueOf(to), Date.valueOf(from));
        return found.isEmpty() ? null : found.get(0);
    }

    public PeriodResponse add(String sheetId, String name, LocalDate from, LocalDate to) {
        jdbc.update("INSERT INTO period (sheet_id, name, from_date, to_date) VALUES (?, ?, ?, ?)", sheetId, name,
                Date.valueOf(from), Date.valueOf(to));
        return new PeriodResponse(name, from.toString(), to.toString());
    }
}
