package net.officefloor.hq.app.sheet;

import java.math.BigDecimal;
import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * Soft-close an open period of a sheet: its due-total and each person's figure for it are fixed as they are now,
 * but claims dated in it can still change. Taken by the roles that may close a period. An unknown, closed or
 * already soft-closed period is refused and nothing changes. Writes PERIOD_SOFT_CLOSED.
 */
public class SoftClosePeriod {
    public void softClose(@PathVariable("sheetId") String sheetId, @PathVariable("name") String name,
            @RequestHeader(name = "X-User", required = false) String user, SheetStore store, Audit audit,
            Out<SheetResponse> sheet) throws InvalidSheetException {
        String id = SheetIds.check(sheetId);
        Viewers.refuse(id, user, store);
        Archives.refuse(id, store);
        String period = name == null ? "" : name.strip();
        store.ensure(id);
        SheetResponse before = SheetResponse.of(id, store);
        PeriodResponse now = before.periods().stream()
                .filter(p -> p.name().equals(period)).findFirst().orElse(null);
        if (now == null) {
            throw new InvalidSheetException("No such period on this sheet.");
        }
        Permissions.check(id, "close", user, store, "Your role may not close a period.");
        if (now.closed()) {
            throw new InvalidSheetException("The period is already closed.");
        }
        if (now.soft() || !store.softClosePeriod(id, period, new BigDecimal(now.dueTotal()),
                ClosePeriod.figures(before, period))) {
            throw new InvalidSheetException("The period is already soft-closed.");
        }
        store.fixPoolCuts(id, period, before.pools());
        audit.record(AuditLines.line("PERIOD_SOFT_CLOSED", id, user, "period=" + period,
                "total=" + now.dueTotal()));
        sheet.set(SheetResponse.of(id, store));
    }
}
