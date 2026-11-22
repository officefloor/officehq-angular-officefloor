package net.officefloor.hq.app.rollup;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import net.officefloor.hq.app.history.AsOfSheets;
import net.officefloor.hq.app.setting.SettingsRepository;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * The figures of every sheet below this one (children naming it as parent, and theirs), added up, and the sheet's own;
 * read live, or, while the screen shows an as-of date, each sheet as it stood at the end of that date (with that date
 * as its today). A sheet not yet made then adds nothing.
 */
public class ListDescendantFigures {
    public void list(@PathVariable("sheetId") String sheetId, SettingsRepository settings, Rollup rollup, AsOfSheets asOf,
            ObjectResponse<DescendantFiguresResponse> response) {
        String root = sheetId == null ? "" : sheetId.trim();
        LocalDate date = AsOfSheets.date();
        Set<String> seen = new LinkedHashSet<>();
        seen.add(root);
        Deque<String> queue = new ArrayDeque<>(settings.children(root));
        int sheets = 0;
        int people = 0;
        BigDecimal due = BigDecimal.ZERO.setScale(2);
        BigDecimal overdue = BigDecimal.ZERO.setScale(2);
        while (!queue.isEmpty()) {
            String id = queue.poll();
            if (!seen.add(id)) {
                continue;
            }
            Rollup.Snapshot figures = snapshot(id, date, rollup, asOf);
            sheets++;
            people += figures.people().size();
            due = due.add(figures.dueTotal());
            overdue = overdue.add(figures.overdueTotal());
            queue.addAll(settings.children(id));
        }
        Rollup.Snapshot own = snapshot(root, date, rollup, asOf);
        response.send(new DescendantFiguresResponse(sheets, people, due.setScale(2).toPlainString(),
                overdue.setScale(2).toPlainString(), own.people().size(), own.dueTotal().setScale(2).toPlainString(),
                own.overdueTotal().setScale(2).toPlainString()));
    }

    private static Rollup.Snapshot snapshot(String id, LocalDate date, Rollup rollup, AsOfSheets asOf) {
        if (date == null) {
            return rollup.snapshot(id);
        }
        Rollup.Snapshot past = asOf.read(id, date, () -> rollup.snapshot(id));
        return past == null ? new Rollup.Snapshot(Map.of()) : past;
    }
}
