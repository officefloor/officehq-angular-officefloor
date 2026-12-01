package net.officefloor.hq.app.statement;

import java.math.BigDecimal;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.officefloor.plugin.variable.Out;
import net.officefloor.hq.app.settings.SettingsRepository;
import net.officefloor.hq.app.asof.AsOfView;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * Works out the figures of every descendant of the sheet, each taken as that sheet shows them now — or, while
 * the screen has an as-of date, each as it stood at the end of that date, with that date as its today.
 */
public class LoadDescendants {
    public void load(@PathVariable("sheetId") String sheetId, SettingsRepository settings, Rollup rollup,
            @RequestParam(name = AsOfView.PARAM, required = false) String asOf, AsOfView view,
            Out<DescendantsResponse> out) {
        String id = sheetId.trim();
        // the tree as it stands: the sheet's descendants, nearest first
        Set<String> seen = new LinkedHashSet<>();
        seen.add(id);
        Deque<String> queue = new ArrayDeque<>();
        queue.add(id);
        List<String> descendants = new ArrayList<>();
        while (!queue.isEmpty()) {
            for (String child : settings.children(queue.poll())) {
                if (seen.add(child)) {
                    queue.add(child);
                    descendants.add(child);
                }
            }
        }
        out.set(view.read(id, descendants, asOf, () -> {
            int people = 0;
            BigDecimal due = BigDecimal.ZERO.setScale(2);
            BigDecimal overdue = BigDecimal.ZERO.setScale(2);
            for (String child : descendants) {
                Rollup.Snapshot s = rollup.take(child);
                people += s.people().size();
                due = due.add(new BigDecimal(s.dueTotal()));
                overdue = overdue.add(new BigDecimal(s.overdueTotal()));
            }
            Rollup.Snapshot own = rollup.take(id);
            return new DescendantsResponse(people, due.toPlainString(), overdue.toPlainString(), own.people().size(),
                    own.dueTotal(), own.overdueTotal());
        }));
    }
}
