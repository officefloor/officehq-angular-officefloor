package net.officefloor.hq.app.statement;

import java.math.BigDecimal;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import net.officefloor.hq.app.claim.ClaimRepository;
import net.officefloor.hq.app.claim.ClaimResponse;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.person.PersonResponse;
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
            PersonRepository personRepository, ClaimRepository claimRepository,
            @RequestParam(name = AsOfView.PARAM, required = false) String asOf, @RequestParam(name = AsOfView.PREVIEW, required = false) String preview, AsOfView view,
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
        out.set(view.read(id, descendants, asOf, preview, () -> {
            int people = 0;
            int overdueCount = 0;
            BigDecimal due = BigDecimal.ZERO.setScale(2);
            BigDecimal overdue = BigDecimal.ZERO.setScale(2);
            Map<String, BigDecimal> grades = new TreeMap<>();
            Map<String, Integer> statuses = new TreeMap<>();
            List<DescendantsResponse.DescendantPerson> persons = new ArrayList<>();
            for (String child : descendants) {
                Rollup.Snapshot s = rollup.take(child);
                people += s.people().size();
                for (PersonResponse p : personRepository.list(child)) {
                    Rollup.Figures f = s.people().get(p.id());
                    if (f != null) {
                        overdueCount += f.overdueCount();
                    }
                    if (f != null) {
                        persons.add(new DescendantsResponse.DescendantPerson(child, p.name(),
                                p.aliases() == null ? List.of() : p.aliases(), f.dueTotal(), f.overdueTotal(),
                                f.settledTotal(), f.openTotal(), f.cutTotal()));
                    }
                    if (p.retiredFrom() != null || p.grade() == null || f == null || "n/a".equals(f.dueTotal())) {
                        continue;
                    }
                    grades.merge(p.grade(), new BigDecimal(f.dueTotal()), BigDecimal::add);
                }
                for (ClaimResponse c : claimRepository.list(child)) {
                    statuses.merge(c.status(), 1, Integer::sum);
                }
                due = due.add(new BigDecimal(s.dueTotal()));
                overdue = overdue.add(new BigDecimal(s.overdueTotal()));
            }
            Rollup.Snapshot own = rollup.take(id);
            return new DescendantsResponse(people, due.toPlainString(), overdue.toPlainString(), own.people().size(),
                    own.dueTotal(), own.overdueTotal(), gradeTotals(grades), statuses, persons,
                    overdueCount);
        }));
    }

    private static Map<String, String> gradeTotals(Map<String, BigDecimal> grades) {
        Map<String, String> out = new TreeMap<>();
        grades.forEach((g, d) -> out.put(g, d.setScale(2).toPlainString()));
        return out;
    }
}
