package net.officefloor.hq.app.period;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Repository;

/** Data access for the periods of a sheet. */
@Repository
public class PeriodRepository {

    private static final RowMapper<Period> ROW = (rs, n) -> new Period(rs.getLong("id"), rs.getString("sheet_id"),
            rs.getString("name"), rs.getObject("from_date", LocalDate.class), rs.getObject("to_date", LocalDate.class),
            rs.getBoolean("closed"), rs.getBigDecimal("closed_total"));

    private static final String COLUMNS = "id, sheet_id, name, from_date, to_date, closed, closed_total";

    private final JdbcTemplate jdbc;

    public PeriodRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** Whether the sheet has been loaded (and so exists); locks it so adds are checked one at a time. */
    public boolean lockSheet(String sheetId) {
        return !jdbc.query("SELECT id FROM sheet WHERE id = ? FOR UPDATE", (rs, n) -> rs.getString(1), sheetId)
                .isEmpty();
    }

    /** The periods on the sheet, by from-date. */
    public List<Period> list(String sheetId) {
        return jdbc.query("SELECT " + COLUMNS + " FROM period WHERE sheet_id = ?"
                + " ORDER BY from_date, id", ROW, sheetId);
    }

    /** Whether a period of the name (ignoring case) is on the sheet. */
    public boolean nameTaken(String sheetId, String name) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM period WHERE sheet_id = ? AND name_key = LOWER(?)",
                Integer.class, sheetId, name);
        return n != null && n > 0;
    }

    /** Whether a period on the sheet shares a day with the dates (inclusive). */
    public boolean overlaps(String sheetId, LocalDate from, LocalDate to) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM period WHERE sheet_id = ? AND from_date <= ? AND to_date >= ?",
                Integer.class, sheetId, to, from);
        return n != null && n > 0;
    }

    public Period add(String sheetId, String name, LocalDate from, LocalDate to, String by) {
        GeneratedKeyHolder keys = new GeneratedKeyHolder();
        jdbc.update(con -> {
            var ps = con.prepareStatement(
                    "INSERT INTO period (sheet_id, name, from_date, to_date, added_by) VALUES (?, ?, ?, ?, ?)",
                    new String[] { "id" });
            ps.setString(1, sheetId);
            ps.setString(2, name);
            ps.setObject(3, from);
            ps.setObject(4, to);
            ps.setString(5, by);
            return ps;
        }, keys);
        return new Period(keys.getKey().longValue(), sheetId, name, from, to, false, null);
    }

    /** The period on the sheet with the id. */
    public Optional<Period> find(String sheetId, long id) {
        return jdbc.query("SELECT " + COLUMNS + " FROM period WHERE sheet_id = ? AND id = ?", ROW, sheetId, id)
                .stream().findFirst();
    }

    /** The closed period on the sheet whose dates contain the date, if any. */
    public Optional<Period> closedOn(String sheetId, LocalDate date) {
        return jdbc.query("SELECT " + COLUMNS + " FROM period WHERE sheet_id = ? AND closed"
                + " AND from_date <= ? AND to_date >= ?", ROW, sheetId, date, date).stream().findFirst();
    }

    /** Closes the period with its due-total fixed; false when it was already closed. */
    public boolean close(Period period, BigDecimal total, String by) {
        return jdbc.update("UPDATE period SET closed = TRUE, closed_total = ?, closed_by = ?"
                + " WHERE sheet_id = ? AND id = ? AND NOT closed", total, by, period.sheetId(), period.id()) == 1;
    }

    /** Reopens the closed period, dropping its fixed due-total; false when it was not closed. */
    public boolean reopen(Period period, String by) {
        return jdbc.update("UPDATE period SET closed = FALSE, closed_total = NULL, closed_by = NULL, reopened_by = ?"
                + " WHERE sheet_id = ? AND id = ? AND closed", by, period.sheetId(), period.id()) == 1;
    }
}
