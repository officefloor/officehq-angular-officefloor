package net.officefloor.hq.app.sheet;

import java.time.LocalDate;
import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * Add a period to a sheet. A blank or taken name, a bad date, a to-date before the from-date or dates that
 * overlap another period, or a cap (open claims per person) that is not a whole number of 1 or more, are
 * refused and nothing changes.
 */
public class AddPeriod {
    public void add(@PathVariable("sheetId") String sheetId, @RequestBody PeriodRequest request,
            @RequestHeader(name = "X-User", required = false) String user, SheetStore store, Audit audit,
            Out<SheetResponse> sheet) throws InvalidSheetException {
        String id = SheetIds.check(sheetId);
        Viewers.refuse(id, user, store);
        Archives.refuse(id, store);
        String name = Periods.name(request);
        LocalDate from = Periods.date(request == null ? null : request.from(), "from");
        LocalDate to = Periods.date(request == null ? null : request.to(), "to");
        if (to.isBefore(from)) {
            throw new InvalidSheetException("The to-date must be on or after the from-date.");
        }
        Integer cap = Periods.cap(request);
        store.ensure(id);
        Rollup before = Rollup.of(id, store);
        store.addPeriod(id, name, from, to, cap);
        String line = AuditLines.line("PERIOD_ADDED", id, user, "period=" + name, "from=" + from, "to=" + to);
        audit.record(cap == null ? line : line + " cap=" + cap);
        sheet.set(Rollup.record(before, id, user, store, audit));
    }
}
