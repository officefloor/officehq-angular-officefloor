package net.officefloor.hq.app.consolidated;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.Rollup;
import net.officefloor.hq.app.claim.ClaimRepository;
import net.officefloor.hq.app.claim.ClaimResponse;
import net.officefloor.hq.app.person.PersonResponse;
import net.officefloor.hq.app.history.AsOf;
import net.officefloor.hq.app.history.ChangeHistory;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.rate.RateRepository;
import net.officefloor.hq.app.setting.SettingRepository;
import net.officefloor.hq.app.sheet.InvalidSheetException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * The figures of the sheet's descendants, added up (see {@link ConsolidatedResponse}). With an as-of date,
 * every sheet of the tree (the sheet itself included) is read as it stood at the end of that day, with
 * that date as its today.
 */
public class ListConsolidated {
    public void list(@PathVariable("sheetId") String sheetId,
            @RequestParam(value = "asof", required = false) String asof, ChangeHistory history,
            SettingRepository settings, PersonRepository people, ClaimRepository claims, SheetRepository sheets,
            Rollup rollup, Audit audit,
            ObjectResponse<ConsolidatedResponse> response) throws InvalidSheetException {
        String id = SheetIds.id(sheetId);
        LocalDate date = AsOf.parse(asof);
        Set<String> seen = new HashSet<>();
        seen.add(id);
        Deque<String> todo = new ArrayDeque<>(settings.children(id));
        int count = 0;
        BigDecimal due = BigDecimal.ZERO.setScale(2);
        BigDecimal overdue = BigDecimal.ZERO.setScale(2);
        Map<String, BigDecimal> gradeDues = new LinkedHashMap<>();
        Map<String, Integer> statusCounts = new LinkedHashMap<>();
        List<ConsolidatedResponse.Member> members = new java.util.ArrayList<>();
        int overdueCount = 0;
        while (!todo.isEmpty()) {
            String s = todo.poll();
            if (!seen.add(s)) continue;
            Figures f = figures(s, date, history, people, claims, sheets, rollup, audit);
            count += f.people();
            f.gradeDues().forEach((g, d) -> gradeDues.merge(g, d, BigDecimal::add));
            f.statusCounts().forEach((st, n) -> statusCounts.merge(st, n, Integer::sum));
            members.addAll(f.members());
            overdueCount += overdueCount(f.snapshot());
            due = due.add(f.snapshot().dueTotal());
            overdue = overdue.add(f.snapshot().overdueTotal());
            todo.addAll(settings.children(s));
        }
        Figures self = figures(id, date, history, people, claims, sheets, rollup, audit);
        response.send(new ConsolidatedResponse(count, due.setScale(2).toPlainString(), overdue.setScale(2).toPlainString(),
                self.people(), self.snapshot().dueTotal().setScale(2).toPlainString(),
                self.snapshot().overdueTotal().setScale(2).toPlainString(), text(gradeDues), statusCounts,
                text(self.gradeDues()), self.statusCounts(), members, self.members(),
                overdueCount, overdueCount(self.snapshot())));
    }

    /** How many of a sheet's claims that count are overdue, over its people. */
    private static int overdueCount(Rollup.Snapshot snapshot) {
        return snapshot.people().values().stream().mapToInt(Rollup.Figures::overdueCount).sum();
    }

    /** Amounts as two-decimal text. */
    private static Map<String, String> text(Map<String, BigDecimal> amounts) {
        Map<String, String> out = new LinkedHashMap<>();
        amounts.forEach((k, v) -> out.put(k, v.setScale(2).toPlainString()));
        return out;
    }

    /**
     * A sheet's people count and figures; per grade, the due-totals of its people not retired on that grade on
     * its today (n/a adds nothing); per status, how many of its claims have it.
     */
    record Figures(int people, Rollup.Snapshot snapshot, Map<String, BigDecimal> gradeDues,
            Map<String, Integer> statusCounts, List<ConsolidatedResponse.Member> members) {
    }

    private static Figures of(List<PersonResponse> list, List<ClaimResponse> claimList, LocalDate today,
            Rollup.Snapshot snapshot) {
        Map<String, BigDecimal> gradeDues = new LinkedHashMap<>();
        for (PersonResponse p : list) {
            if (p.retiredFrom() != null) continue;
            String grade = p.gradeOn(today == null ? null : today.toString());
            Rollup.Figures f = snapshot.people().get(p.id());
            BigDecimal d = f == null || f.due() == null ? BigDecimal.ZERO : f.due();
            gradeDues.merge(grade, d, BigDecimal::add);
        }
        Map<String, Integer> statusCounts = new LinkedHashMap<>();
        for (ClaimResponse c : claimList) statusCounts.merge(c.status(), 1, Integer::sum);
        List<ConsolidatedResponse.Member> members = new java.util.ArrayList<>();
        for (PersonResponse p : list) {
            List<String> names = new java.util.ArrayList<>();
            names.add(p.name());
            if (p.aliases() != null) names.addAll(p.aliases());
            Rollup.Figures f = snapshot.people().get(p.id());
            String d = f == null ? "0.00" : f.due() == null ? null : f.due().setScale(2).toPlainString();
            String o = f == null ? "0.00" : f.overdue().setScale(2).toPlainString();
            String st = f == null ? "0.00" : f.settledTotal().setScale(2).toPlainString();
            String op = f == null ? "0.00" : f.openTotal().setScale(2).toPlainString();
            String cu = f == null ? "0.00" : f.cutTotal().setScale(2).toPlainString();
            members.add(new ConsolidatedResponse.Member(names, d, o, st, op, cu));
        }
        return new Figures(list.size(), snapshot, gradeDues, statusCounts, members);
    }

    /** A sheet's figures now, or (with a date) as it stood at the end of that day, with that date as its today. */
    static Figures figures(String sheet, LocalDate date, ChangeHistory history, PersonRepository people,
            ClaimRepository claims, SheetRepository sheets, Rollup rollup, Audit audit) {
        if (date == null)
            return of(people.list(sheet), claims.list(sheet), sheets.today(sheet), rollup.snapshot(sheet));
        return history.asOf(sheet, date, jdbc -> {
            PersonRepository p = new PersonRepository(jdbc);
            ClaimRepository c = new ClaimRepository(jdbc);
            SettingRepository st = new SettingRepository(jdbc);
            SheetRepository sh = new SheetRepository(jdbc);
            Rollup r = new Rollup(sh, p, c, new RateRepository(jdbc), st,
                        new net.officefloor.hq.app.pool.PoolRepository(jdbc), audit);
            return of(p.list(sheet), c.list(sheet), sh.today(sheet), r.snapshot(sheet));
        });
    }
}
