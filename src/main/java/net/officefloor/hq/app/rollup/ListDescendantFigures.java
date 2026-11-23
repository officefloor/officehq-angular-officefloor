package net.officefloor.hq.app.rollup;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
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
        Map<String, BigDecimal> gradeDue = new TreeMap<>();
        Map<String, Integer> statusCounts = new TreeMap<>();
        int overdueCount = 0;
        java.util.List<DescendantFiguresResponse.PersonFigures> persons = new java.util.ArrayList<>();
        while (!queue.isEmpty()) {
            String id = queue.poll();
            if (!seen.add(id)) {
                continue;
            }
            Rollup.Snapshot figures = snapshot(id, date, rollup, asOf);
            sheets++;
            people += figures.people().size();
            figures.people().values().forEach(f -> persons.add(DescendantFiguresResponse.PersonFigures.from(f)));
            due = due.add(figures.dueTotal());
            overdue = overdue.add(figures.overdueTotal());
            Rollup.Breakdown parts = breakdown(id, date, rollup, asOf);
            parts.gradeDue().forEach((g, d) -> gradeDue.merge(g, d, BigDecimal::add));
            parts.statusCounts().forEach((st, n) -> statusCounts.merge(st, n, Integer::sum));
            overdueCount += parts.overdueCount();
            queue.addAll(settings.children(id));
        }
        Rollup.Snapshot own = snapshot(root, date, rollup, asOf);
        Rollup.Breakdown ownBreakdown = breakdown(root, date, rollup, asOf);
        response.send(new DescendantFiguresResponse(sheets, people, due.setScale(2).toPlainString(),
                overdue.setScale(2).toPlainString(), own.people().size(), own.dueTotal().setScale(2).toPlainString(),
                own.overdueTotal().setScale(2).toPlainString(), format(gradeDue), statusCounts,
                format(ownBreakdown.gradeDue()), ownBreakdown.statusCounts(), persons,
                own.people().values().stream().map(DescendantFiguresResponse.PersonFigures::from).toList(),
                overdueCount, ownBreakdown.overdueCount()));
    }

    private static Rollup.Breakdown breakdown(String id, LocalDate date, Rollup rollup, AsOfSheets asOf) {
        if (date == null) {
            return rollup.breakdown(id);
        }
        Rollup.Breakdown past = asOf.read(id, date, () -> rollup.breakdown(id));
        return past == null ? new Rollup.Breakdown(Map.of(), Map.of(), 0) : past;
    }

    private static Map<String, String> format(Map<String, BigDecimal> figures) {
        Map<String, String> out = new TreeMap<>();
        figures.forEach((k, v) -> out.put(k, v.setScale(2).toPlainString()));
        return out;
    }

    private static Rollup.Snapshot snapshot(String id, LocalDate date, Rollup rollup, AsOfSheets asOf) {
        if (date == null) {
            return rollup.snapshot(id);
        }
        Rollup.Snapshot past = asOf.read(id, date, () -> rollup.snapshot(id));
        return past == null ? new Rollup.Snapshot(Map.of()) : past;
    }
}
