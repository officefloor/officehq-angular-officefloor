package net.officefloor.hq.app.period;

import java.sql.Date;
import java.time.LocalDate;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

/** Persists each sheet's periods. */
@Repository
public class PeriodStore {

    private final JdbcTemplate jdbc;

    public PeriodStore(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    private static final RowMapper<Period> ROW = (rs, i) -> new Period(rs.getString("name"),
            rs.getDate("from_date").toLocalDate().toString(), rs.getDate("to_date").toLocalDate().toString(),
            rs.getBoolean("closed"), money(rs.getObject("closed_cents", Long.class)));

    private static String money(Long cents) {
        if (cents == null) return null;
        long a = Math.abs(cents);
        return (cents < 0 ? "-" : "") + String.format("%d.%02d", a / 100, a % 100);
    }

    /** The sheet's periods, by from-date. */
    public List<Period> list(String sheetId) {
        return jdbc.query("SELECT name, from_date, to_date, closed, closed_cents FROM period WHERE sheet_id = ?"
                + " ORDER BY from_date, id", ROW, sheetId);
    }

    /** The named period of the sheet; null when none. */
    public Period find(String sheetId, String name) {
        List<Period> found = jdbc.query("SELECT name, from_date, to_date, closed, closed_cents FROM period"
                + " WHERE sheet_id = ? AND name = ?", ROW, sheetId, name);
        return found.isEmpty() ? null : found.get(0);
    }

    /** Close an open period, fixing its due-total; false when it is already closed. */
    public boolean close(String sheetId, String name, long cents, String user) {
        return jdbc.update("UPDATE period SET closed = TRUE, closed_cents = ?, closed_by = ?"
                + " WHERE sheet_id = ? AND name = ? AND closed = FALSE", cents, user, sheetId, name) == 1;
    }

    /** Reopen a closed period, dropping its fixed due-total; false when it is not closed. */
    public boolean reopen(String sheetId, String name) {
        return jdbc.update("UPDATE period SET closed = FALSE, closed_cents = NULL, closed_by = NULL"
                + " WHERE sheet_id = ? AND name = ? AND closed = TRUE", sheetId, name) == 1;
    }

    /** The name of the closed period whose dates contain the date; null when none does. */
    public String closedOn(String sheetId, LocalDate date) {
        List<String> found = jdbc.queryForList("SELECT name FROM period WHERE sheet_id = ? AND closed = TRUE"
                + " AND from_date <= ? AND to_date >= ?", String.class, sheetId, Date.valueOf(date), Date.valueOf(date));
        return found.isEmpty() ? null : found.get(0);
    }

    /** The name of the period whose dates contain the date; null when none does. */
    public String nameOn(String sheetId, LocalDate date) {
        List<String> found = jdbc.queryForList("SELECT name FROM period WHERE sheet_id = ?"
                + " AND from_date <= ? AND to_date >= ?", String.class, sheetId, Date.valueOf(date), Date.valueOf(date));
        return found.isEmpty() ? null : found.get(0);
    }

    /** Add a period, refusing a name already on the sheet or dates overlapping another period. */
    public synchronized Period add(String sheetId, PeriodInput in) throws InvalidPeriodException {
        Integer named = jdbc.queryForObject("SELECT COUNT(*) FROM period WHERE sheet_id = ? AND name = ?",
                Integer.class, sheetId, in.name());
        if (named != null && named > 0)
            throw new InvalidPeriodException("A period named " + in.name() + " is already on the sheet.");
        List<String> overlapping = jdbc.queryForList(
                "SELECT name FROM period WHERE sheet_id = ? AND from_date <= ? AND to_date >= ? ORDER BY from_date",
                String.class, sheetId, Date.valueOf(in.to()), Date.valueOf(in.from()));
        if (!overlapping.isEmpty())
            throw new InvalidPeriodException("The dates overlap period " + overlapping.get(0) + ".");
        jdbc.update("INSERT INTO period (sheet_id, name, from_date, to_date, added_by) VALUES (?, ?, ?, ?, ?)",
                sheetId, in.name(), Date.valueOf(in.from()), Date.valueOf(in.to()), in.user());
        return new Period(in.name(), in.from().toString(), in.to().toString(), false, null);
    }
}
