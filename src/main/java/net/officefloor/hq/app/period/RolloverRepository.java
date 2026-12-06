package net.officefloor.hq.app.period;

import java.sql.Date;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Stores each rollover made on a sheet, so the last one can be undone. */
@Repository
public class RolloverRepository {

    /** A rollover: who made it, on which sheet-today, the old fiscal year, and what it generated and set. */
    public record Rollover(long id, String user, LocalDate madeOn, int fy, List<Long> periodIds,
            List<Long> openingIds, boolean undone) {
    }

    private final JdbcTemplate jdbc;

    public RolloverRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** Records a rollover. */
    public void add(String sheetId, String user, LocalDate madeOn, int fy, List<Long> periodIds,
            List<Long> openingIds) {
        jdbc.update("INSERT INTO rollover (sheet_id, user_name, made_on, fy, period_ids, opening_ids)"
                + " VALUES (?, ?, ?, ?, ?, ?)", sheetId, user, Date.valueOf(madeOn), fy, join(periodIds),
                join(openingIds));
    }

    /** The sheet's last rollover; null when none was made. */
    public Rollover last(String sheetId) {
        List<Rollover> found = jdbc.query("SELECT id, user_name, made_on, fy, period_ids, opening_ids, undone"
                + " FROM rollover WHERE sheet_id = ? ORDER BY id DESC LIMIT 1",
                (rs, i) -> new Rollover(rs.getLong(1), rs.getString(2), rs.getDate(3).toLocalDate(), rs.getInt(4),
                        split(rs.getString(5)), split(rs.getString(6)), rs.getBoolean(7)),
                sheetId);
        return found.isEmpty() ? null : found.get(0);
    }

    /** Takes the rollover back: removes the opening rows it set and the periods it generated, and marks it undone. */
    public void undo(String sheetId, Rollover r) {
        for (Long id : r.openingIds()) {
            jdbc.update("DELETE FROM opening WHERE sheet_id = ? AND id = ?", sheetId, id);
        }
        for (Long id : r.periodIds()) {
            jdbc.update("DELETE FROM opening WHERE sheet_id = ? AND period_id = ?", sheetId, id);
            jdbc.update("DELETE FROM period_person_total WHERE period_id = ?", id);
            jdbc.update("DELETE FROM period WHERE sheet_id = ? AND id = ?", sheetId, id);
        }
        jdbc.update("UPDATE rollover SET undone = TRUE WHERE id = ?", r.id());
    }

    private static String join(List<Long> ids) {
        return ids.stream().map(String::valueOf).collect(Collectors.joining(","));
    }

    private static List<Long> split(String s) {
        if (s == null || s.isBlank()) return List.of();
        return Arrays.stream(s.split(",")).map(Long::valueOf).toList();
    }
}
