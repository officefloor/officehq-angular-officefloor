package net.officefloor.hq.app.sheet;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.SignedInUser;
import net.officefloor.hq.app.period.Period;
import net.officefloor.hq.app.period.PeriodCloser;
import net.officefloor.hq.app.period.PeriodStore;
import net.officefloor.hq.app.rollup.Rollup;
import net.officefloor.hq.app.settings.SettingsStore;
import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * PUT /api/sheets/{sheetId}/today: refused (nothing written) when the permission matrix does not let the
 * user's role change the today (blank: anyone but a viewer); first, with the score log on, audit one SCORE line per person (list order)
 * with their score on the day being left; then audit one SNAPSHOT line per person (list order) with their
 * due-total on the day being left; then store the sheet's new today; when the sheet has grace days, close
 * (in order of their to-dates, as a close by hand would) every open period whose to-date plus the grace
 * days is before the new today; release every claim lock on the sheet, auditing each with auto=yes; then audit the figures the change moved
 * (no line of its own) and answer with the sheet.
 */
public class SaveToday {
    public void save(@PathVariable("sheetId") String sheetId, @Val LocalDate today, SheetStore store,
            @RequestHeader(name = SignedInUser.HEADER, required = false) String user, Rollup rollup,
            SettingsStore settings, PeriodStore periods, PeriodCloser closer, Audit audit,
            net.officefloor.hq.app.claim.ClaimLockStore locks, net.officefloor.hq.app.asof.AsOfHistory history,
            net.officefloor.hq.app.person.PersonStore people, ObjectResponse<SheetResponse> response) throws InvalidSheetRequestException {
        String id = SheetIds.check(sheetId);
        String by = SignedInUser.name(user);
        // the permission matrix decides who may change the today (blank: anyone but a viewer)
        if (!settings.allowed(id, by, "today")) {
            throw new InvalidSheetRequestException("Your role (" + settings.role(id, by) + ") may not change the sheet's today.");
        }
        Rollup.Snapshot before = rollup.snapshot(id);
        LocalDate dayLeft = store.today(id);
        // with the score log on: one SCORE per person, in list order, with the score on the day being left
        if (settings.scoreLog(id)) {
            for (Rollup.Figures f : before.people().values()) {
                audit.record("SCORE sheet=" + id + " by=" + by + " name=" + f.name() + " score=" + f.score());
            }
        }
        // one SNAPSHOT per person, in list order, with the due-total on the day being left
        for (Rollup.Figures f : before.people().values()) {
            audit.record("SNAPSHOT sheet=" + id + " by=" + by + " name=" + f.name() + " due-total=" + f.dueTotal());
        }
        store.setToday(id, today);
        // what follows (snapshot lines, auto-closes, lock releases) is made on the new today: keep the sheet
        // as it stood before it, so a view as of an earlier date does not see it
        history.beforeChange(id);
        // and keep each as a snapshot line on the person: the day being left and that due-total
        for (java.util.Map.Entry<Long, Rollup.Figures> e : before.people().entrySet()) {
            people.recordSnapshot(id, e.getKey(), dayLeft, e.getValue().dueTotal());
        }
        locks.releaseAll(id);
        Integer grace = settings.graceDays(id);
        if (grace != null) {
            List<Period> due = periods.list(id).stream().filter(p -> !p.closed())
                    .filter(p -> LocalDate.parse(p.to()).plusDays(grace).isBefore(today))
                    .sorted(Comparator.comparing(Period::to)).toList();
            for (Period p : due) {
                Period closed = closer.close(id, periods.lockForClose(id, p.name()));
                audit.record("PERIOD_CLOSED sheet=" + id + " by=" + by + " period=" + closed.name() + " total="
                        + closed.closedTotal() + " auto=yes");
            }
        }
        rollup.report(id, by, before);
        response.send(SheetResponse.of(id, store));
    }
}
