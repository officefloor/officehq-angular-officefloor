package net.officefloor.hq.app.period;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.sheet.SheetStore;
import net.officefloor.hq.app.statement.Rollup;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** PUT /api/sheets/{sheetId}/periods/{name}: close a period, fixing its due-total, and return it. */
public class ClosePeriod {
    public void close(@PathVariable("sheetId") String sheetId, @PathVariable("name") String name,
            @RequestBody PeriodActionRequest request, SheetStore sheets, PeriodStore store, Rollup rollup,
            Audit audit, ObjectResponse<Period> response) throws InvalidPeriodException {
        String sheet = sheetId == null ? "" : sheetId.trim();
        String period = name == null ? "" : name.trim();
        String user = request == null || request.user() == null ? "" : request.user().trim();
        String action = request == null || request.action() == null ? "" : request.action().trim();
        if (user.isEmpty()) throw new InvalidPeriodException("Sign in first.");
        if (!"close".equals(action)) throw new InvalidPeriodException("Unknown period action.");
        if (sheets.today(sheet) == null) throw new InvalidPeriodException("Load the sheet first.");
        Period p = store.find(sheet, period);
        if (p == null) throw new InvalidPeriodException("No such period on this sheet.");
        if (p.closed()) throw new InvalidPeriodException("The period is already closed.");
        long cents = rollup.dueCentsBetween(sheet, p.from(), p.to());
        if (!store.close(sheet, period, cents, user))
            throw new InvalidPeriodException("The period was changed by someone else; reload the sheet.");
        Period saved = store.find(sheet, period);
        audit.change("PERIOD_CLOSED", sheet, user, "period=" + saved.name(), "total=" + saved.closedTotal());
        response.send(saved);
    }
}
