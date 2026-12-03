package net.officefloor.hq.app.period;

import java.math.BigDecimal;
import java.sql.Date;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Stores each sheet's last rollover: who made it, on which sheet-today, the periods it made and openings it set. */
@Repository
public class RolloverRepository {

    /** The last rollover of a sheet. */
    public record LastRollover(String user, LocalDate madeOn, int fy) {
    }

    private final JdbcTemplate jdbc;

    public RolloverRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** Records a rollover as the sheet's last, replacing any before it. */
    public void record(String sheetId, String user, LocalDate madeOn, int fy) {
        jdbc.update("DELETE FROM rollover WHERE sheet_id = ?", sheetId);
        jdbc.update("INSERT INTO rollover (sheet_id, by_user, made_on, fy) VALUES (?, ?, ?, ?)", sheetId, user,
                Date.valueOf(madeOn), fy);
    }

    /** Records the periods (by name) the sheet's last rollover generated. */
    public void periods(String sheetId, Collection<String> names) {
        for (String name : names) {
            jdbc.update("INSERT INTO rollover_period (sheet_id, period_id) SELECT ?, id FROM period "
                    + "WHERE sheet_id = ? AND name_key = ?", sheetId, sheetId, name.toLowerCase(Locale.ROOT));
        }
    }

    /** Records an opening balance the sheet's last rollover added. */
    public void opening(String sheetId, String periodName, long personId, BigDecimal amount) {
        jdbc.update("INSERT INTO rollover_opening (sheet_id, period_id, person_id, amount) SELECT ?, id, ?, ? "
                + "FROM period WHERE sheet_id = ? AND name_key = ?", sheetId, personId, amount, sheetId,
                periodName.toLowerCase(Locale.ROOT));
    }

    public Optional<LastRollover> last(String sheetId) {
        return jdbc.query("SELECT by_user, made_on, fy FROM rollover WHERE sheet_id = ?",
                (rs, n) -> new LastRollover(rs.getString("by_user"), rs.getDate("made_on").toLocalDate(),
                        rs.getInt("fy")), sheetId).stream().findFirst();
    }

    /** How many claims of the sheet are dated within a period the last rollover generated. */
    public int claimsInGenerated(String sheetId) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM claim c JOIN period p ON p.sheet_id = c.sheet_id "
                + "JOIN rollover_period r ON r.period_id = p.id AND r.sheet_id = p.sheet_id "
                + "WHERE c.sheet_id = ? AND c.claim_date BETWEEN p.from_date AND p.to_date", Integer.class, sheetId);
        return n == null ? 0 : n;
    }

    /** Undoes the sheet's last rollover: its openings are taken back and its periods removed. */
    public void undo(String sheetId) {
        List<Object[]> openings = jdbc.query("SELECT period_id, person_id, amount FROM rollover_opening WHERE sheet_id = ?",
                (rs, n) -> new Object[] { rs.getLong(1), rs.getLong(2), rs.getBigDecimal(3) }, sheetId);
        for (Object[] o : openings) {
            jdbc.update("UPDATE period_opening SET amount = amount - ? WHERE period_id = ? AND person_id = ?", o[2],
                    o[0], o[1]);
            jdbc.update("DELETE FROM period_opening WHERE period_id = ? AND person_id = ? AND amount = 0", o[0], o[1]);
        }
        List<Long> ids = jdbc.queryForList("SELECT period_id FROM rollover_period WHERE sheet_id = ?", Long.class,
                sheetId);
        jdbc.update("DELETE FROM rollover WHERE sheet_id = ?", sheetId);
        for (Long pid : ids) {
            jdbc.update("DELETE FROM period_person_total WHERE period_id = ?", pid);
            jdbc.update("DELETE FROM period WHERE id = ? AND sheet_id = ?", pid, sheetId);
        }
    }
}
