package net.officefloor.hq.app.period;

import java.sql.Date;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Persists each sheet's periods. */
@Repository
public class PeriodStore {

    private final JdbcTemplate jdbc;

    public PeriodStore(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** The sheet's periods, by from-date. */
    public List<Period> list(String sheetId) {
        return jdbc.query("SELECT name, from_date, to_date FROM period WHERE sheet_id = ? ORDER BY from_date, id",
                (rs, i) -> new Period(rs.getString("name"), rs.getDate("from_date").toLocalDate().toString(),
                        rs.getDate("to_date").toLocalDate().toString()),
                sheetId);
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
        return new Period(in.name(), in.from().toString(), in.to().toString());
    }
}
