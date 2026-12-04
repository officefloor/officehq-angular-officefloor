package net.officefloor.hq.app.consolidated;

import java.math.BigDecimal;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.officefloor.hq.app.rollup.Rollup;
import net.officefloor.hq.app.settings.SettingsStore;
import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * GET /api/sheets/{sheetId}/consolidated: the figures of the sheet's descendants (the sheets naming it as
 * their parent, and theirs in turn), each sheet's taken as that sheet shows it now, and the sheet's own figures
 * as it stands now. The screen adds its own (the ones here while it shows the sheet as of a date).
 */
public class ListConsolidated {
    public void list(@PathVariable("sheetId") String sheetId, SettingsStore settings, Rollup rollup,
            ObjectResponse<Consolidated> response) throws InvalidSheetRequestException {
        String sheet = SheetIds.check(sheetId);
        Set<String> seen = new LinkedHashSet<>();
        seen.add(sheet);
        Deque<String> todo = new ArrayDeque<>();
        todo.add(sheet);
        int people = 0;
        BigDecimal due = BigDecimal.ZERO.setScale(2);
        BigDecimal overdue = BigDecimal.ZERO.setScale(2);
        while (!todo.isEmpty()) {
            String at = todo.poll();
            List<String> children = settings.jdbc().queryForList(
                    "SELECT id FROM sheet WHERE parent = ? ORDER BY id", String.class, at);
            for (String child : children) {
                if (!seen.add(child)) {
                    continue;
                }
                todo.add(child);
                Rollup.Snapshot s = rollup.snapshot(child);
                people += s.people().size();
                due = due.add(new BigDecimal(s.dueTotal()));
                overdue = overdue.add(new BigDecimal(s.overdueTotal()));
            }
        }
        // the sheet's own figures as it stands now: a consolidated view is never as of a date
        Rollup.Snapshot own = rollup.snapshot(sheet);
        response.send(new Consolidated(people, due.toPlainString(), overdue.toPlainString(), own.people().size(),
                own.dueTotal(), own.overdueTotal()));
    }
}
