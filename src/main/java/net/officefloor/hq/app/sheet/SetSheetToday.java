package net.officefloor.hq.app.sheet;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import net.officefloor.hq.app.Rollup;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** Change a sheet's today. A refused change writes nothing. */
public class SetSheetToday {
    public void set(@PathVariable("sheetId") String sheetId, @RequestBody SetTodayRequest request,
            SheetRepository repository, Rollup rollup, net.officefloor.hq.app.period.PeriodRepository periods,
            net.officefloor.hq.app.Audit audit, net.officefloor.hq.app.setting.SettingRepository settings,
            net.officefloor.hq.app.claim.ClaimRepository claims, net.officefloor.hq.app.person.PersonRepository people, ObjectResponse<SheetResponse> response)
            throws InvalidSheetException {
        String id = SheetIds.id(sheetId);
        String by = SheetIds.user(request == null ? null : request.by());
        settings.refuseViewer(id, by);
        // The permission matrix's today entry (blank: anyone but a viewer) decides who may change it.
        if (!settings.allowed(id, "today", by)) throw new InvalidSheetException("Your role may not change the sheet's today.");
        String raw = request == null || request.today() == null ? "" : request.today().trim();
        if (!raw.matches("\\d{4}-\\d{2}-\\d{2}")) throw new InvalidSheetException("Enter today as yyyy-mm-dd.");
        LocalDate today;
        try {
            today = LocalDate.parse(raw);
        } catch (DateTimeParseException e) {
            throw new InvalidSheetException("Enter a real date.");
        }
        if (repository.today(id) == null) throw new InvalidSheetException("Load the sheet first.");
        Rollup.Snapshot figuresBefore = rollup.snapshot(id);
        // While the score log is on, first one SCORE per person, in list order, with the score on the day being left.
        java.util.List<String> snapshotLines = new java.util.ArrayList<>();
        if (settings.scoreLog(id))
            for (Rollup.Figures f : figuresBefore.people().values())
                snapshotLines.add("SCORE sheet=" + id + " by=" + by + " name=" + f.name() + " score=" + f.score());
        // One SNAPSHOT per person, in list order, with the due-total on the day being left.
        for (Rollup.Figures f : figuresBefore.people().values())
            snapshotLines.add("SNAPSHOT sheet=" + id + " by=" + by + " name=" + f.name()
                    + " due-total=" + (f.due() == null ? "n/a" : f.due().toPlainString()));
        // Written while the day being left is still the sheet's today (so a delegation in force then
        // marks them); the sheet exists, so the change below goes through.
        for (String line : snapshotLines) audit.record(line);
        LocalDate left = repository.today(id);
        if (!repository.setToday(id, today)) throw new InvalidSheetException("Load the sheet first.");
        // The snapshot lines are stored once the new today is in force: a view as of the day being left
        // does not show them yet.
        for (java.util.Map.Entry<Long, Rollup.Figures> e : figuresBefore.people().entrySet())
            people.recordSnapshot(id, e.getKey(), left, e.getValue().due());
        // A new today releases every claim's editor lock.
        claims.unlockAll(id);
        // No audit line of its own. With grace days set, every open period whose to-date plus them is
        // before the new today is closed (earliest to-date first), as a close by hand would; a soft-closed
        // period stays soft-closed.
        Integer grace = settings.graceDays(id);
        if (grace != null) {
            periods.lockSheet(id);
            java.util.List<net.officefloor.hq.app.period.PeriodResponse> due = new java.util.ArrayList<>();
            for (net.officefloor.hq.app.period.PeriodResponse p : periods.list(id))
                if (!p.closed() && !p.soft() && LocalDate.parse(p.to()).plusDays(grace).isBefore(today)) due.add(p);
            due.sort(java.util.Comparator.comparing(net.officefloor.hq.app.period.PeriodResponse::to));
            for (net.officefloor.hq.app.period.PeriodResponse p : due)
                net.officefloor.hq.app.period.PeriodCloser.closeNow(id, by, p, periods, rollup, audit, true);
        }
        // Then only the figures the new today moved.
        rollup.report(id, by, figuresBefore);
        response.send(new SheetResponse(id, today.toString(), false));
    }
}
