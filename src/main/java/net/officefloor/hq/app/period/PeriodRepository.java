package net.officefloor.hq.app.period;

import java.sql.Date;
import java.sql.PreparedStatement;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Repository;

/** Stores each sheet's periods. */
@Repository
public class PeriodRepository {

    private final JdbcTemplate jdbc;

    public PeriodRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** The sheet's periods, by from-date. */
    public List<Period> list(String sheetId) {
        return jdbc.query("SELECT id, sheet_id, name, from_date, to_date, closed, closed_total FROM period"
                + " WHERE sheet_id = ? ORDER BY from_date, id",
                (rs, i) -> new Period(rs.getLong("id"), rs.getString("sheet_id"), rs.getString("name"),
                        rs.getDate("from_date").toLocalDate(), rs.getDate("to_date").toLocalDate(),
                        rs.getBoolean("closed"), (Long) rs.getObject("closed_total", Long.class)),
                sheetId);
    }

    /** The period on the sheet with the id; null when none. */
    public Period find(String sheetId, long id) {
        return list(sheetId).stream().filter(p -> p.id() == id).findFirst().orElse(null);
    }

    /** The closed period on the sheet containing the date; null when none does. */
    public Period closedContaining(String sheetId, java.time.LocalDate date) {
        return list(sheetId).stream().filter(p -> p.closed() && p.contains(date)).findFirst().orElse(null);
    }

    /** Closes the period, fixing its due-total in cents. */
    public void close(long id, long totalCents) {
        jdbc.update("UPDATE period SET closed = TRUE, closed_total = ? WHERE id = ?", totalCents, id);
    }

    /** Reopens the period: no longer closed, its due-total live again. */
    public void reopen(long id) {
        jdbc.update("UPDATE period SET closed = FALSE, closed_total = NULL WHERE id = ?", id);
    }

    /** Locks the sheet's row so periods are added to it one at a time. */
    public void lockSheet(String sheetId) {
        jdbc.queryForList("SELECT id FROM sheet WHERE id = ? FOR UPDATE", sheetId);
    }

    /** Adds a period to the sheet. */
    public Period add(String sheetId, ValidPeriod p) {
        GeneratedKeyHolder keys = new GeneratedKeyHolder();
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement(
                    "INSERT INTO period (sheet_id, name, from_date, to_date) VALUES (?, ?, ?, ?)",
                    new String[] { "id" });
            ps.setString(1, sheetId);
            ps.setString(2, p.name());
            ps.setDate(3, Date.valueOf(p.from()));
            ps.setDate(4, Date.valueOf(p.to()));
            return ps;
        }, keys);
        return new Period(keys.getKey().longValue(), sheetId, p.name(), p.from(), p.to());
    }
}
