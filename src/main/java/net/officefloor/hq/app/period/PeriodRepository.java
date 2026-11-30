package net.officefloor.hq.app.period;

import java.math.BigDecimal;
import java.sql.Date;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

/** Stores the periods of each sheet. */
@Repository
public class PeriodRepository {

    private static final RowMapper<PeriodResponse> ROW = (rs, n) -> new PeriodResponse(rs.getString("name"),
            rs.getDate("from_date").toLocalDate().toString(), rs.getDate("to_date").toLocalDate().toString(),
            rs.getBoolean("closed"),
            rs.getBigDecimal("closed_total") == null ? null : rs.getBigDecimal("closed_total").setScale(2).toPlainString());

    private final JdbcTemplate jdbc;

    public PeriodRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** The sheet's periods, by from-date. */
    public List<PeriodResponse> list(String sheetId) {
        return jdbc.query("SELECT name, from_date, to_date, closed, closed_total FROM period WHERE sheet_id = ? ORDER BY from_date, id",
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
        return new PeriodResponse(name, from.toString(), to.toString(), false, null);
    }

    /** The sheet's period of a name (without regard to case), locked until the transaction ends; empty when none. */
    public Optional<PeriodResponse> lockByName(String sheetId, String name) {
        return jdbc.query("SELECT name, from_date, to_date, closed, closed_total FROM period WHERE sheet_id = ? "
                + "AND name_key = ? FOR UPDATE", ROW, sheetId, name.trim().toLowerCase(Locale.ROOT)).stream().findFirst();
    }

    /** The name of the sheet's period whose dates contain the date, or null when it is in none. */
    public String containing(String sheetId, LocalDate date) {
        List<String> found = jdbc.queryForList("SELECT name FROM period WHERE sheet_id = ? AND from_date <= ? "
                + "AND to_date >= ? ORDER BY from_date LIMIT 1", String.class, sheetId, Date.valueOf(date),
                Date.valueOf(date));
        return found.isEmpty() ? null : found.get(0);
    }

    /** Close a period, fixing its due-total. */
    public void close(String sheetId, String name, BigDecimal total) {
        jdbc.update("UPDATE period SET closed = TRUE, closed_total = ? WHERE sheet_id = ? AND name_key = ?", total,
                sheetId, name.toLowerCase(Locale.ROOT));
    }

    /** Reopen a closed period: its due-total is live again. */
    public void reopen(String sheetId, String name) {
        jdbc.update("UPDATE period SET closed = FALSE, closed_total = NULL WHERE sheet_id = ? AND name_key = ?",
                sheetId, name.toLowerCase(Locale.ROOT));
    }

    /**
     * The name of a closed period on the sheet whose dates contain the date, or null. The period rows
     * containing the date are locked, so a claim change and a close of its period run one after the other.
     */
    public String closedOn(String sheetId, LocalDate date) {
        List<PeriodResponse> found = jdbc.query("SELECT name, from_date, to_date, closed, closed_total FROM period "
                + "WHERE sheet_id = ? AND from_date <= ? AND to_date >= ? FOR UPDATE", ROW, sheetId,
                Date.valueOf(date), Date.valueOf(date));
        return found.stream().filter(PeriodResponse::closed).map(PeriodResponse::name).findFirst().orElse(null);
    }
}
