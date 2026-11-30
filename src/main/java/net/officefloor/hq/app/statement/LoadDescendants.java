package net.officefloor.hq.app.statement;

import java.math.BigDecimal;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.officefloor.plugin.variable.Out;
import net.officefloor.hq.app.settings.SettingsRepository;
import org.springframework.web.bind.annotation.PathVariable;

/** Works out the figures of every descendant of the sheet, each taken as that sheet shows them now. */
public class LoadDescendants {
    public void load(@PathVariable("sheetId") String sheetId, SettingsRepository settings, Rollup rollup,
            Out<DescendantsResponse> out) {
        String id = sheetId.trim();
        Set<String> seen = new HashSet<>();
        seen.add(id);
        Deque<String> queue = new ArrayDeque<>();
        queue.add(id);
        int people = 0;
        BigDecimal due = BigDecimal.ZERO.setScale(2);
        BigDecimal overdue = BigDecimal.ZERO.setScale(2);
        while (!queue.isEmpty()) {
            List<String> children = settings.children(queue.poll());
            for (String child : children) {
                if (!seen.add(child)) {
                    continue;
                }
                queue.add(child);
                Rollup.Snapshot s = rollup.take(child);
                people += s.people().size();
                due = due.add(new BigDecimal(s.dueTotal()));
                overdue = overdue.add(new BigDecimal(s.overdueTotal()));
            }
        }
        Rollup.Snapshot own = rollup.take(id);
        out.set(new DescendantsResponse(people, due.toPlainString(), overdue.toPlainString(), own.people().size(),
                own.dueTotal(), own.overdueTotal()));
    }
}
