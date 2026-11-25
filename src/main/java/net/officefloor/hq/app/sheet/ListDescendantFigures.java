package net.officefloor.hq.app.sheet;

import java.math.BigDecimal;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.officefloor.hq.app.claim.Claim;
import net.officefloor.hq.app.person.Person;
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
            SheetHistory history, net.officefloor.hq.app.person.PersonStore personStore,
            net.officefloor.hq.app.claim.ClaimStore claimStore, SheetStore sheetStore,
            net.officefloor.hq.app.settings.GradeStore grades, ObjectResponse<DescendantFigures> response) {
        LocalDate on = SheetHistory.asOfParam(asOf);
        String root = sheetId == null ? "" : sheetId.trim();
        Set<String> seen = new HashSet<>();
        seen.add(root);
        Deque<String> queue = new ArrayDeque<>();
        queue.add(root);
        Map<String, BigDecimal> gradeCents = new LinkedHashMap<>();
        for (String g : grades.codes(root)) gradeCents.put(g, BigDecimal.ZERO);
        Map<String, Integer> statusCounts = new LinkedHashMap<>();
        for (String st : STATUSES) statusCounts.put(st, 0);
        Map<String, Integer> descendantStatusCounts = new LinkedHashMap<>();
        for (String st : STATUSES) descendantStatusCounts.put(st, 0);
        int descendantOverdue = 0;
        int sheets = 0;
        int people = 0;
        BigDecimal due = BigDecimal.ZERO;
        BigDecimal overdue = BigDecimal.ZERO;
        List<DescendantFigures.PersonFigures> descendantPeople = new java.util.ArrayList<>();
        while (!queue.isEmpty()) {
            String parent = queue.poll();
            List<String> children = jdbc.queryForList("SELECT id FROM sheet WHERE parent_id = ? ORDER BY id",
                    String.class, parent);
            for (String child : children) {
                if (!seen.add(child)) continue;
                queue.add(child);
                Rollup.Snapshot s = on == null ? rollup.snapshot(child) : rollup.snapshotAsOf(child, on, history);
                sheets++;
                descendantPeople.addAll(breakdown(child, s, on, history, personStore, claimStore, sheetStore,
                        gradeCents, statusCounts, descendantStatusCounts));
                descendantOverdue += on == null ? rollup.overdueCount(child) : rollup.overdueCountAsOf(child, on, history);
                people += s.people().size();
                due = due.add(new BigDecimal(s.dueTotal()));
                overdue = overdue.add(new BigDecimal(s.overdueTotal()));
            }
        }
        // the sheet's own figures, as they stand now or as of the date asked for
        Rollup.Snapshot own = on == null ? rollup.snapshot(root) : rollup.snapshotAsOf(root, on, history);
        List<DescendantFigures.PersonFigures> ownPeople =
                breakdown(root, own, on, history, personStore, claimStore, sheetStore, gradeCents, statusCounts, null);
        Map<String, String> gradeDue = new LinkedHashMap<>();
        gradeCents.forEach((g, c) -> gradeDue.put(g, c.setScale(2).toPlainString()));
        response.send(new DescendantFigures(sheets, people, due.setScale(2).toPlainString(),
                overdue.setScale(2).toPlainString(), own.people().size(), own.dueTotal(), own.overdueTotal(), gradeDue,
                statusCounts, descendantPeople, ownPeople, descendantStatusCounts, descendantOverdue));
    }

    private static final List<String> STATUSES = List.of("DRAFT", "OPEN", "PENDING", "SETTLED", "VOID", "REVIEW");

    /** Adds one sheet's per-grade due-totals (people not retired, on their grade on the sheet's today)
     *  and per-status claim counts into the tree's; returns each of its people's figures. */
    private static List<DescendantFigures.PersonFigures> breakdown(String sheetId, Rollup.Snapshot snap, LocalDate on, SheetHistory history,
            net.officefloor.hq.app.person.PersonStore personStore, net.officefloor.hq.app.claim.ClaimStore claimStore,
            SheetStore sheetStore, Map<String, BigDecimal> gradeCents, Map<String, Integer> statusCounts,
            Map<String, Integer> alsoStatusCounts) {
        List<Person> people;
        List<Claim> claims;
        LocalDate today;
        if (on == null) {
            people = personStore.list(sheetId);
            claims = claimStore.list(sheetId);
            today = sheetStore.today(sheetId);
        } else {
            SheetHistory.State then = history.view(sheetId, on);
            people = then.people();
            claims = then.claims();
            today = on;
        }
        String day = today == null ? null : today.toString();
        List<DescendantFigures.PersonFigures> figures = new java.util.ArrayList<>();
        for (Person p : people) {
            Rollup.Figures f = snap.people().get(p.id());
            if (f == null) continue;
            figures.add(new DescendantFigures.PersonFigures(p.name(), p.aliases() == null ? List.of() : p.aliases(),
                    "n/a".equals(f.dueTotal()) ? null : f.dueTotal(), f.overdueTotal(),
                    Rollup.money(f.settled()), Rollup.money(f.open()), Rollup.money(f.cut())));
        }
        for (Person p : people) {
            if (p.retiredFrom() != null) continue;
            String grade = p.grades() == null ? p.grade() : p.gradeOn(day);
            if (grade == null) continue;
            gradeCents.putIfAbsent(grade, BigDecimal.ZERO);
            Rollup.Figures f = snap.people().get(p.id());
            if (f == null || "n/a".equals(f.dueTotal())) continue;
            gradeCents.merge(grade, new BigDecimal(f.dueTotal()), BigDecimal::add);
        }
        for (Claim c : claims) {
            if (statusCounts.containsKey(c.status())) statusCounts.merge(c.status(), 1, Integer::sum);
            if (alsoStatusCounts != null && alsoStatusCounts.containsKey(c.status()))
                alsoStatusCounts.merge(c.status(), 1, Integer::sum);
        }
        return figures;
    }
}
