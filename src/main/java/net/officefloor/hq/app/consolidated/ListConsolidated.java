package net.officefloor.hq.app.consolidated;

import java.math.BigDecimal;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.LinkedHashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.officefloor.hq.app.claim.Claim;
import net.officefloor.hq.app.claim.ClaimStore;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.person.PersonStore;
import java.util.Set;
import net.officefloor.hq.app.asof.AsOfHistory;
import net.officefloor.hq.app.rollup.Rollup;
import net.officefloor.hq.app.settings.SettingsStore;
import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * GET /api/sheets/{sheetId}/consolidated: the figures of the sheet's descendants (the sheets naming it as
 * their parent, and theirs in turn), each taken as that sheet shows it, and the sheet's own figures
 * (as of a date, while the screen shows one: every sheet of the tree as it stood at the end of that day). The
 * screen adds its own figures as it shows them.
 */
public class ListConsolidated {
    public void list(@PathVariable("sheetId") String sheetId,
            @RequestHeader(name = AsOfHistory.HEADER, required = false) String asOf, AsOfHistory history,
            SettingsStore settings, Rollup rollup, PersonStore personStore, ClaimStore claimStore,
            ObjectResponse<Consolidated> response)
            throws InvalidSheetRequestException {
        String sheet = SheetIds.check(sheetId);
        // the tree as it is now (the parent links are kept outside the sheets' history)
        List<String> tree = descendants(settings, sheet);
        // shown as of a date: every sheet of the tree as it stood at the end of that day, that date its today
        response.send(history.readTree(sheet, tree, asOf, () -> figures(rollup, personStore, claimStore, sheet, tree)));
    }

    private static List<String> descendants(SettingsStore settings, String sheet) {
        Set<String> seen = new LinkedHashSet<>();
        seen.add(sheet);
        Deque<String> todo = new ArrayDeque<>();
        todo.add(sheet);
        java.util.List<String> found = new java.util.ArrayList<>();
        while (!todo.isEmpty()) {
            String at = todo.poll();
            List<String> children = settings.jdbc().queryForList(
                    "SELECT id FROM sheet WHERE parent = ? ORDER BY id", String.class, at);
            for (String child : children) {
                if (!seen.add(child)) {
                    continue;
                }
                todo.add(child);
                found.add(child);
            }
        }
        return found;
    }

    private static Consolidated figures(Rollup rollup, PersonStore personStore, ClaimStore claimStore,
            String sheet, List<String> tree) {
        Map<String, BigDecimal> byGrade = new LinkedHashMap<>();
        for (String g : SettingsStore.GRADES) {
            byGrade.put(g, BigDecimal.ZERO.setScale(2));
        }
        Map<String, Integer> byStatus = new LinkedHashMap<>();
        int people = 0;
        BigDecimal due = BigDecimal.ZERO.setScale(2);
        BigDecimal overdue = BigDecimal.ZERO.setScale(2);
        List<String> dueFigures = new java.util.ArrayList<>();
        List<String> overdueFigures = new java.util.ArrayList<>();
        List<List<String>> names = new java.util.ArrayList<>();
        for (String child : tree) {
            Rollup.Snapshot s = rollup.snapshot(child);
            people += s.people().size();
            due = due.add(new BigDecimal(s.dueTotal()));
            overdue = overdue.add(new BigDecimal(s.overdueTotal()));
            for (Rollup.Figures f : s.people().values()) {
                if (!"n/a".equals(f.dueTotal())) {
                    dueFigures.add(f.dueTotal());
                }
                overdueFigures.add(f.overdueTotal());
            }
            for (Person p : personStore.list(child)) {
                Rollup.Figures f = s.people().get(p.id());
                if (f != null) {
                    List<String> known = new java.util.ArrayList<>();
                    known.add(p.name());
                    if (p.aliases() != null) {
                        known.addAll(p.aliases());
                    }
                    names.add(known);
                }
                if (p.retiredFrom() != null || f == null || "n/a".equals(f.dueTotal())) {
                    continue;
                }
                byGrade.merge(p.grade(), new BigDecimal(f.dueTotal()), BigDecimal::add);
            }
            for (Claim c : claimStore.list(child)) {
                byStatus.merge(c.status(), 1, Integer::sum);
            }
        }
        Map<String, String> gradeDue = new LinkedHashMap<>();
        byGrade.forEach((g, v) -> gradeDue.put(g, v.toPlainString()));
        Rollup.Snapshot own = rollup.snapshot(sheet);
        return new Consolidated(people, due.toPlainString(), overdue.toPlainString(), own.people().size(),
                own.dueTotal(), own.overdueTotal(), gradeDue, byStatus, dueFigures, overdueFigures, names);
    }
}
