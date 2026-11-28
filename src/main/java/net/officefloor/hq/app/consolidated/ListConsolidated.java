package net.officefloor.hq.app.consolidated;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashSet;
import java.util.Set;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.Rollup;
import net.officefloor.hq.app.claim.ClaimRepository;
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
            SettingRepository settings, PersonRepository people, Rollup rollup, Audit audit,
            ObjectResponse<ConsolidatedResponse> response) throws InvalidSheetException {
        String id = SheetIds.id(sheetId);
        LocalDate date = AsOf.parse(asof);
        Set<String> seen = new HashSet<>();
        seen.add(id);
        Deque<String> todo = new ArrayDeque<>(settings.children(id));
        int count = 0;
        BigDecimal due = BigDecimal.ZERO.setScale(2);
        BigDecimal overdue = BigDecimal.ZERO.setScale(2);
        while (!todo.isEmpty()) {
            String s = todo.poll();
            if (!seen.add(s)) continue;
            Figures f = figures(s, date, history, people, rollup, audit);
            count += f.people();
            due = due.add(f.snapshot().dueTotal());
            overdue = overdue.add(f.snapshot().overdueTotal());
            todo.addAll(settings.children(s));
        }
        Figures self = figures(id, date, history, people, rollup, audit);
        response.send(new ConsolidatedResponse(count, due.setScale(2).toPlainString(), overdue.setScale(2).toPlainString(),
                self.people(), self.snapshot().dueTotal().setScale(2).toPlainString(),
                self.snapshot().overdueTotal().setScale(2).toPlainString()));
    }

    /** A sheet's people count and figures. */
    private record Figures(int people, Rollup.Snapshot snapshot) {
    }

    /** A sheet's figures now, or (with a date) as it stood at the end of that day, with that date as its today. */
    private static Figures figures(String sheet, LocalDate date, ChangeHistory history, PersonRepository people,
            Rollup rollup, Audit audit) {
        if (date == null) return new Figures(people.list(sheet).size(), rollup.snapshot(sheet));
        return history.asOf(sheet, date, jdbc -> {
            PersonRepository p = new PersonRepository(jdbc);
            ClaimRepository c = new ClaimRepository(jdbc);
            SettingRepository st = new SettingRepository(jdbc);
            Rollup r = new Rollup(new SheetRepository(jdbc), p, c, new RateRepository(jdbc), st, audit);
            return new Figures(p.list(sheet).size(), r.snapshot(sheet));
        });
    }
}
