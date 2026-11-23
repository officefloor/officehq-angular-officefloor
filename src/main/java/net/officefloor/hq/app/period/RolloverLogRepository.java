package net.officefloor.hq.app.period;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

/** Data access for the rollovers made on a sheet, so the last can be undone. */
@Repository
public class RolloverLogRepository {

    private final JdbcTemplate jdbc;

    public RolloverLogRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** Log a rollover with the periods it generated and the openings it added. */
    public void record(String sheetId, String fy, String madeBy, LocalDate madeOn, List<String> periods,
            List<RolloverRecord.Opening> openings) {
        KeyHolder keys = new GeneratedKeyHolder();
        jdbc.update(con -> {
            var ps = con.prepareStatement("INSERT INTO rollover_log (sheet_id, fy, made_by, made_on) VALUES (?, ?, ?, ?)",
                    new String[] { "id" });
            ps.setString(1, sheetId);
            ps.setString(2, fy);
            ps.setString(3, madeBy);
            ps.setObject(4, madeOn);
            return ps;
        }, keys);
        long id = keys.getKey().longValue();
        for (String p : periods) {
            jdbc.update("INSERT INTO rollover_log_period (log_id, period_name) VALUES (?, ?)", id, p);
        }
        for (RolloverRecord.Opening o : openings) {
            jdbc.update("INSERT INTO rollover_log_opening (log_id, period_name, person_id, amount) VALUES (?, ?, ?, ?)",
                    id, o.periodName(), o.personId(), o.amount());
        }
    }

    /** The last rollover made on the sheet, if any (undone or not). */
    public Optional<RolloverRecord> last(String sheetId) {
        return jdbc.query("SELECT id, sheet_id, fy, made_by, made_on, undone FROM rollover_log WHERE sheet_id = ?"
                + " ORDER BY id DESC LIMIT 1", (rs, n) -> {
                    long id = rs.getLong("id");
                    return new RolloverRecord(id, rs.getString("sheet_id"), rs.getString("fy"), rs.getString("made_by"),
                            rs.getObject("made_on", LocalDate.class), rs.getBoolean("undone"), List.of(), List.of());
                }, sheetId).stream().findFirst().map(r -> new RolloverRecord(r.id(), r.sheetId(), r.fy(), r.madeBy(),
                        r.madeOn(), r.undone(),
                        jdbc.queryForList("SELECT period_name FROM rollover_log_period WHERE log_id = ? ORDER BY period_name",
                                String.class, r.id()),
                        jdbc.query("SELECT period_name, person_id, amount FROM rollover_log_opening WHERE log_id = ?",
                                (rs, n) -> new RolloverRecord.Opening(rs.getString(1), rs.getLong(2), rs.getBigDecimal(3)),
                                r.id())));
    }

    /** Mark a logged rollover undone. */
    public void markUndone(long id) {
        jdbc.update("UPDATE rollover_log SET undone = TRUE WHERE id = ?", id);
    }
}
