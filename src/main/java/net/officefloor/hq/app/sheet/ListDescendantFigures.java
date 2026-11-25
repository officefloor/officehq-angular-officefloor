package net.officefloor.hq.app.sheet;

import java.math.BigDecimal;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.time.LocalDate;
import net.officefloor.hq.app.statement.Rollup;
import net.officefloor.hq.app.statement.SheetHistory;
import org.springframework.web.bind.annotation.RequestParam;
import net.officefloor.web.ObjectResponse;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * GET /api/sheets/{sheetId}/descendants: a sheet's children are the sheets naming it as their parent;
 * this adds up, over its children, their children and so on (each once, the sheet itself never), the
 * number of people, the due-total and the overdue-total each of those sheets shows; with the sheet's
 * own figures. With {@code asOf}, every sheet of the tree is taken as it stood at the end of that day,
 * with that date as its today.
 */
public class ListDescendantFigures {
    public void list(@PathVariable("sheetId") String sheetId,
            @RequestParam(value = "asOf", required = false) String asOf, JdbcTemplate jdbc, Rollup rollup,
            SheetHistory history, ObjectResponse<DescendantFigures> response) {
        LocalDate on = SheetHistory.asOfParam(asOf);
        String root = sheetId == null ? "" : sheetId.trim();
        Set<String> seen = new HashSet<>();
        seen.add(root);
        Deque<String> queue = new ArrayDeque<>();
        queue.add(root);
        int sheets = 0;
        int people = 0;
        BigDecimal due = BigDecimal.ZERO;
        BigDecimal overdue = BigDecimal.ZERO;
        while (!queue.isEmpty()) {
            String parent = queue.poll();
            List<String> children = jdbc.queryForList("SELECT id FROM sheet WHERE parent_id = ? ORDER BY id",
                    String.class, parent);
            for (String child : children) {
                if (!seen.add(child)) continue;
                queue.add(child);
                Rollup.Snapshot s = on == null ? rollup.snapshot(child) : rollup.snapshotAsOf(child, on, history);
                sheets++;
                people += s.people().size();
                due = due.add(new BigDecimal(s.dueTotal()));
                overdue = overdue.add(new BigDecimal(s.overdueTotal()));
            }
        }
        // the sheet's own figures, as they stand now or as of the date asked for
        Rollup.Snapshot own = on == null ? rollup.snapshot(root) : rollup.snapshotAsOf(root, on, history);
        response.send(new DescendantFigures(sheets, people, due.setScale(2).toPlainString(),
                overdue.setScale(2).toPlainString(), own.people().size(), own.dueTotal(), own.overdueTotal()));
    }
}
