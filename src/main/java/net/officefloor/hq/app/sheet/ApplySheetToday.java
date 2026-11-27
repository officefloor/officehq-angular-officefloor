package net.officefloor.hq.app.sheet;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

/** Change a sheet's today. A date that is not a real yyyy-MM-dd date is refused and nothing changes, as is a user whose role the permission matrix does not allow to change
 * the today (by default anyone but a viewer). Periods past their to-date plus the grace days are then closed
 * (PERIOD_CLOSED auto=yes). Moving the today first writes one SNAPSHOT line per person (due-total on the day left)
 * before the periods close; figures it moves are audited after. */
public class ApplySheetToday {
    public void apply(@PathVariable("sheetId") String sheetId, @RequestBody TodayRequest request,
            @RequestHeader(name = "X-User", required = false) String user, SheetStore store, Audit audit,
            Out<SheetResponse> sheet) throws InvalidSheetException {
        String id = SheetIds.check(sheetId);
        Viewers.refuse(id, user, store);
        Archives.refuse(id, store);
        Permissions.check(id, "today", user, store, "Your role may not change the sheet's today.");
        String text = request == null || request.date() == null ? "" : request.date().trim();
        LocalDate today;
        try {
            today = LocalDate.parse(text);
        } catch (DateTimeParseException e) {
            throw new InvalidSheetException("Today must be a date (yyyy-mm-dd).");
        }
        store.ensure(id);
        Rollup before = Rollup.of(id, store);
        LocalDate left = store.today(id);
        // the sheet's own snapshot (as of the day left) is kept first, so it holds none of the lines written now
        store.setToday(id, today);
        if (!today.equals(left)) {
            before.snapshot(id, user, audit, store, left); // each person's due-total on the day being left
        }
        ClosePeriod.autoClose(id, user, store, audit);
        sheet.set(Rollup.record(before, id, user, store, audit));
    }
}
