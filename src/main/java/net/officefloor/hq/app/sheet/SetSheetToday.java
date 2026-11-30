package net.officefloor.hq.app.sheet;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** Changes the sheet's today. A missing or malformed date is refused and changes nothing. */
public class SetSheetToday {
    public void set(@PathVariable("sheetId") String sheetId, @RequestBody SetTodayRequest request, net.officefloor.hq.app.setting.SettingRepository viewerRoles,
            SheetRepository repository, net.officefloor.hq.app.Rollup rollup,
            net.officefloor.hq.app.period.PeriodRepository periods, net.officefloor.hq.app.claim.ClaimRepository claims,
            net.officefloor.hq.app.person.PersonRepository people, net.officefloor.hq.app.pool.PoolRepository pools,
            net.officefloor.hq.app.Audit audit,
            Out<SheetResponse> sheet) throws InvalidSheetException {
        net.officefloor.hq.app.setting.ViewerGuard.refuse(viewerRoles, sheetId, request == null ? null : request.user(), InvalidSheetException::new);
        String id = sheetId == null ? "" : sheetId.trim();
        String by = request == null || request.user() == null ? "" : request.user().trim();
        String date = request == null || request.today() == null ? "" : request.today().trim();
        if (id.isEmpty() || id.length() > 200) {
            throw new InvalidSheetException("Enter a sheet id");
        }
        if (by.isEmpty() || by.length() > 200) {
            throw new InvalidSheetException("Sign in first");
        }
        if (!viewerRoles.allows(id, by, "today")) {
            throw new InvalidSheetException(viewerRoles.refusal(id, "today", "change the sheet's today"));
        }
        LocalDate today;
        try {
            today = LocalDate.parse(date);
        } catch (DateTimeParseException e) {
            throw new InvalidSheetException("Enter today's date as yyyy-mm-dd");
        }
        LocalDate was = claims.sheetExists(id) ? repository.today(id) : null;
        if (was != null && !today.equals(was)) {
            // Each person's due-total as it stood on the day being left.
            rollup.scores(id, by);
            rollup.snapshot(id, by, today);
        }
        if (!repository.setToday(id, today)) {
            throw new InvalidSheetException("Load the sheet first");
        }
        if (!today.equals(was)) {
            // A new today closes every open claim editor: their locks are released.
            claims.unlockAll(id);
        }
        autoClose(id, by, today, viewerRoles, periods, claims, people, pools, audit);
        rollup.record(id, by);
        sheet.set(SheetResponse.of(id, repository));
    }

    /**
     * With grace days set, closes every open period whose to-date plus the grace days is before the new
     * today, in order of their to-dates, as a close by hand would, each recorded with auto=yes.
     */
    private static void autoClose(String id, String by, LocalDate today, net.officefloor.hq.app.setting.SettingRepository settings,
            net.officefloor.hq.app.period.PeriodRepository periods, net.officefloor.hq.app.claim.ClaimRepository claims,
            net.officefloor.hq.app.person.PersonRepository people, net.officefloor.hq.app.pool.PoolRepository pools,
            net.officefloor.hq.app.Audit audit) throws InvalidSheetException {
        String grace = settings.graceDays(id);
        if (grace.isEmpty()) return;
        int days = Integer.parseInt(grace);
        var due = periods.list(id).stream().filter(p -> !p.closed() && p.to().plusDays(days).isBefore(today))
                .sorted(java.util.Comparator.comparing(net.officefloor.hq.app.period.Period::to)
                        .thenComparing(net.officefloor.hq.app.period.Period::id))
                .toList();
        for (var period : due) {
            try {
                var closed = net.officefloor.hq.app.period.PeriodCloser.closeNow(period, by, periods, claims, people, pools);
                audit.record(net.officefloor.hq.app.period.PeriodCloser.line(closed, by) + " auto=yes");
            } catch (net.officefloor.hq.app.period.InvalidPeriodException e) {
                throw new InvalidSheetException(e.getMessage());
            }
        }
    }
}
