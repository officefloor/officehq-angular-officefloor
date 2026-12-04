package net.officefloor.hq.app.snapshot;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.officefloor.hq.app.rollup.Rollup;
import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.web.ObjectResponse;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * GET /api/sheets/{sheetId}/snapshot-compare?from=&to=: one line per person, in list order,
 * {@code <name> <then> <now>}. {@code then} is the due-total of the SNAPSHOT written when the sheet's today was
 * changed away from the from-date (the latest such when there are several; empty when none); {@code now} is
 * likewise for the to-date, or the person's due-total now when the to-date is blank. Each line is trimmed, so an
 * empty figure leaves no trailing space.
 */
public class CompareSnapshots {
    public void compare(@PathVariable("sheetId") String sheetId,
            @RequestParam(name = "from", required = false) String from,
            @RequestParam(name = "to", required = false) String to, Rollup rollup, JdbcTemplate jdbc,
            ObjectResponse<List<String>> response) throws InvalidSheetRequestException {
        String sheet = SheetIds.check(sheetId);
        Map<Long, String> thenFigures = snapshotsOn(jdbc, sheet, from);
        boolean toNow = to == null || to.isBlank();
        Map<Long, String> nowFigures = toNow ? Map.of() : snapshotsOn(jdbc, sheet, to);
        List<String> lines = new ArrayList<>();
        for (Map.Entry<Long, Rollup.Figures> e : rollup.snapshot(sheet).people().entrySet()) {
            String then = thenFigures.getOrDefault(e.getKey(), "");
            String now = toNow ? e.getValue().dueTotal() : nowFigures.getOrDefault(e.getKey(), "");
            lines.add((e.getValue().name() + " " + then + " " + now).replaceAll("\\s+$", ""));
        }
        response.send(lines);
    }

    /** Each person's due-total in the latest SNAPSHOT written leaving the date; none when the date is not one. */
    private static Map<Long, String> snapshotsOn(JdbcTemplate jdbc, String sheet, String date) {
        Map<Long, String> found = new HashMap<>();
        java.time.LocalDate day;
        try {
            day = java.time.LocalDate.parse(date == null ? "" : date.trim());
        } catch (java.time.format.DateTimeParseException ex) {
            return found;
        }
        jdbc.query("SELECT person_id, due_total FROM person_snapshot WHERE sheet_id = ? AND day_left = ? ORDER BY id",
                (java.sql.ResultSet rs) -> {
                    found.put(rs.getLong(1), rs.getString(2));
                }, sheet, java.sql.Date.valueOf(day));
        return found;
    }
}
