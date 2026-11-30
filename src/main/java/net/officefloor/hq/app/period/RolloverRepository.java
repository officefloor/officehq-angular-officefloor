package net.officefloor.hq.app.period;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Data access for the rollovers made on a sheet, and for taking the last one back. */
@Repository
public class RolloverRepository {

    private final JdbcTemplate jdbc;

    public RolloverRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** Records a rollover made on the sheet's today. */
    public void record(String sheetId, String fy, String by, List<Long> periodIds,
            List<RolloverRecord.Opening> openings) {
        String ids = periodIds.stream().map(String::valueOf).collect(Collectors.joining(","));
        String sets = openings.stream().map(o -> o.periodId() + ":" + o.personId() + "=" + o.amount().toPlainString())
                .collect(Collectors.joining(","));
        jdbc.update("INSERT INTO rollover (sheet_id, fy, made_by, made_on, period_ids, openings)"
                + " SELECT ?, ?, ?, today, ?, ? FROM sheet WHERE id = ?", sheetId, fy, by, ids, sets, sheetId);
    }

    /** The last rollover made on the sheet, if any. */
    public Optional<RolloverRecord> last(String sheetId) {
        return jdbc.query("SELECT id, fy, made_by, made_on, period_ids, openings, undone FROM rollover"
                + " WHERE sheet_id = ? ORDER BY id DESC FETCH FIRST 1 ROWS ONLY", (rs, n) -> {
                    List<Long> ids = new ArrayList<>();
                    String text = rs.getString("period_ids");
                    if (text != null && !text.isEmpty()) {
                        for (String s : text.split(",")) ids.add(Long.parseLong(s));
                    }
                    List<RolloverRecord.Opening> sets = new ArrayList<>();
                    String o = rs.getString("openings");
                    if (o != null && !o.isEmpty()) {
                        for (String s : o.split(",")) {
                            String[] pk = s.split("=");
                            String[] ip = pk[0].split(":");
                            sets.add(new RolloverRecord.Opening(Long.parseLong(ip[0]), Long.parseLong(ip[1]),
                                    new BigDecimal(pk[1])));
                        }
                    }
                    return new RolloverRecord(rs.getLong("id"), sheetId, rs.getString("fy"), rs.getString("made_by"),
                            rs.getObject("made_on", LocalDate.class), ids, sets, rs.getBoolean("undone"));
                }, sheetId).stream().findFirst();
    }

    /** Takes the rollover back: its openings are subtracted, its periods removed, and it is marked undone. */
    public void undo(RolloverRecord rollover) {
        for (RolloverRecord.Opening o : rollover.openings()) {
            jdbc.update("UPDATE period_person_opening SET amount = amount - ? WHERE period_id = ? AND person_id = ?",
                    o.amount(), o.periodId(), o.personId());
            jdbc.update("DELETE FROM period_person_opening WHERE period_id = ? AND person_id = ? AND amount = 0",
                    o.periodId(), o.personId());
        }
        for (long periodId : rollover.periodIds()) {
            for (String table : List.of("period_person_opening", "period_person_total", "period_person_carried",
                    "period_log", "period_pool_cut")) {
                jdbc.update("DELETE FROM " + table + " WHERE period_id = ?", periodId);
            }
            jdbc.update("DELETE FROM claim_number_seq WHERE sheet_id = ? AND seq_key = ?", rollover.sheetId(),
                    "p" + periodId);
            jdbc.update("DELETE FROM period WHERE sheet_id = ? AND id = ?", rollover.sheetId(), periodId);
        }
        jdbc.update("UPDATE rollover SET undone = TRUE WHERE id = ?", rollover.id());
    }
}
