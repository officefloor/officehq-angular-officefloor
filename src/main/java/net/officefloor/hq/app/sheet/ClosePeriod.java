package net.officefloor.hq.app.sheet;

import java.math.BigDecimal;
import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * Close a period of a sheet, fixing its due-total as it is now. An unknown or already closed period is
 * refused and nothing changes.
 */
public class ClosePeriod {
    public void close(@PathVariable("sheetId") String sheetId, @PathVariable("name") String name,
            @RequestHeader(name = "X-User", required = false) String user, SheetStore store, Audit audit,
            Out<SheetResponse> sheet) throws InvalidSheetException {
        String id = SheetIds.check(sheetId);
        String period = name == null ? "" : name.strip();
        store.ensure(id);
        PeriodResponse now = SheetResponse.of(id, store).periods().stream()
                .filter(p -> p.name().equals(period)).findFirst().orElse(null);
        if (now == null) {
            throw new InvalidSheetException("No such period on this sheet.");
        }
        if (now.closed()) {
            throw new InvalidSheetException("The period is already closed.");
        }
        if (!store.closePeriod(id, period, new BigDecimal(now.dueTotal()))) {
            throw new InvalidSheetException("The period is already closed.");
        }
        audit.record(AuditLines.line("PERIOD_CLOSED", id, user, "period=" + period, "total=" + now.dueTotal()));
        sheet.set(SheetResponse.of(id, store));
    }
}
