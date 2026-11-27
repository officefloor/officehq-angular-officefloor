package net.officefloor.hq.app.sheet;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import net.officefloor.hq.app.Audit;

/**
 * The sheet's figures at one moment: each person's claimed, due-total and overdue-total (in list order: by their positions) and
 * the sheet's totals. Taken before and after a change, it audits what the change moved: one ROLLUP line per
 * person whose figures changed (a new person counts as changed), then a TOTALS line when the totals changed, then,
 * when the sheet has an alert threshold, an ALERT line for each person (in list order) whose due-total went from at or
 * below it (or none) to above it.
 */
final class Rollup {

    private record Figures(String name, String claimed, String dueTotal, String overdueTotal, long score) {
    }

    private final Map<Long, Figures> people = new LinkedHashMap<>();
    private final String claimedTotal;
    private final String dueTotal;
    private final String overdueTotal;

    private Rollup(SheetResponse sheet) {
        for (PersonResponse p : sheet.people()) {
            people.put(p.id(), new Figures(p.name(), p.claimed(), p.dueTotal(), p.overdueTotal(), p.score()));
        }
        this.claimedTotal = sheet.claimedTotal();
        this.dueTotal = sheet.dueTotal();
        this.overdueTotal = sheet.overdueTotal();
    }

    /** The sheet's figures as the store holds them now. */
    static Rollup of(String id, SheetStore store) {
        return new Rollup(SheetResponse.of(id, store));
    }

    /**
     * Record one SNAPSHOT line per person, in list order, with the due-total as it stood in these figures, and keep
     * each as the person's snapshot line for the day being left. While the score log is on, first one SCORE line per person,
     * in list order, with the score as it stood in these figures.
     */
    void snapshot(String id, String user, Audit audit, SheetStore store, LocalDate left) {
        if (store.scoreLog(id)) {
            people.values().forEach(p -> audit.record(AuditLines.line("SCORE", id, user, "name=" + p.name(),
                    "score=" + p.score())));
        }
        people.forEach((pid, p) -> store.addPersonSnapshot(id, pid, left, p.dueTotal()));
        people.values().forEach(p -> audit.record(AuditLines.line("SNAPSHOT", id, user, "name=" + p.name(),
                "due-total=" + (p.dueTotal() == null ? "n/a" : p.dueTotal()))));
    }

    /** Record a ROLLUP line for every person on the sheet now, in list order, then its TOTALS line. */
    static void recordAll(String id, String user, SheetStore store, Audit audit) {
        Rollup now = new Rollup(SheetResponse.of(id, store));
        now.people.values().forEach(p -> audit.record(AuditLines.line("ROLLUP", id, user, "person=" + p.name(),
                "claimed=" + p.claimed(), "due-total=" + (p.dueTotal() == null ? "n/a" : p.dueTotal()),
                "overdue-total=" + p.overdueTotal())));
        audit.record(AuditLines.line("TOTALS", id, user, "claimed-total=" + now.claimedTotal,
                "due-total=" + now.dueTotal, "overdue-total=" + now.overdueTotal));
    }

    /** Whether a due-total (null = none) is above the threshold. */
    private static boolean above(String dueTotal, BigDecimal threshold) {
        return dueTotal != null && new BigDecimal(dueTotal).compareTo(threshold) > 0;
    }

    /** Record the lines for what moved from {@code before} to the sheet now; returns the sheet now. */
    static SheetResponse record(Rollup before, String id, String user, SheetStore store, Audit audit) {
        SheetResponse sheet = SheetResponse.of(id, store);
        Rollup after = new Rollup(sheet);
        after.people.forEach((pid, now) -> {
            Figures was = before.people.get(pid);
            if (was == null || !Objects.equals(was.claimed(), now.claimed())
                    || !Objects.equals(was.dueTotal(), now.dueTotal())
                    || !Objects.equals(was.overdueTotal(), now.overdueTotal())) {
                audit.record(AuditLines.line("ROLLUP", id, user, "person=" + now.name(),
                        "claimed=" + now.claimed(),
                        "due-total=" + (now.dueTotal() == null ? "n/a" : now.dueTotal()),
                        "overdue-total=" + now.overdueTotal()));
            }
        });
        if (!Objects.equals(before.claimedTotal, after.claimedTotal)
                || !Objects.equals(before.dueTotal, after.dueTotal)
                || !Objects.equals(before.overdueTotal, after.overdueTotal)) {
            audit.record(AuditLines.line("TOTALS", id, user, "claimed-total=" + after.claimedTotal,
                    "due-total=" + after.dueTotal, "overdue-total=" + after.overdueTotal));
        }
        BigDecimal threshold = store.alertThreshold(id);
        if (threshold != null) {
            after.people.forEach((pid, now) -> {
                Figures was = before.people.get(pid);
                if (above(now.dueTotal(), threshold) && (was == null || !above(was.dueTotal(), threshold))) {
                    audit.record(AuditLines.line("ALERT", id, user, "name=" + now.name(),
                            "due-total=" + now.dueTotal()));
                }
            });
        }
        return sheet;
    }
}
