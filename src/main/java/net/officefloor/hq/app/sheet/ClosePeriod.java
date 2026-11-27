package net.officefloor.hq.app.sheet;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;
import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * Close a period of a sheet, fixing its due-total as it is now. An unknown or already closed period is
 * refused and nothing changes, as is a user whose role the permission matrix does not allow to close.
 */
public class ClosePeriod {
    public void close(@PathVariable("sheetId") String sheetId, @PathVariable("name") String name,
            @RequestHeader(name = "X-User", required = false) String user, SheetStore store, Audit audit,
            Out<SheetResponse> sheet) throws InvalidSheetException {
        String id = SheetIds.check(sheetId);
        Viewers.refuse(id, user, store);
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
        if (!store.closePeriod(id, period, new BigDecimal(now.dueTotal()), figures(before, period))) {
            throw new InvalidSheetException("The period is already closed.");
        }
        audit.record(AuditLines.line("PERIOD_CLOSED", id, user, "period=" + period, "total=" + now.dueTotal()));
        sheet.set(SheetResponse.of(id, store));
    }

    /** Each person's due-total for the period, by person id. */
    private static Map<Long, BigDecimal> figures(SheetResponse sheet, String period) {
        Map<Long, BigDecimal> map = new HashMap<>();
        for (PersonResponse p : sheet.people()) {
            for (PersonPeriodResponse f : p.periods()) {
                if (f.name().equals(period)) {
                    map.put(p.id(), new BigDecimal(f.dueTotal()));
                }
            }
        }
        return map;
    }
}
