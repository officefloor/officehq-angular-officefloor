package net.officefloor.hq.app.sheet;

import net.officefloor.plugin.variable.Out;
import net.officefloor.web.HttpHeaderParameter;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Closes a period of the sheet, fixing its due-total as it is now, and publishes the sheet; refused when the sheet
 * has no such period or it is already closed. A soft-closed period is closed with its figures fixed afresh. The sheet's row is locked first, so two users closing at once cannot
 * both close it.
 */
public class ClosePeriod {
    public void close(@PathVariable("sheetId") String sheetId, @PathVariable("periodName") String periodName,
            @HttpHeaderParameter(SheetAudit.USER_HEADER) String user, SheetAudit audit, SheetRepository repository,
            Out<Sheet> sheet) throws InvalidSheetIdException, InvalidPeriodException {
        String id = SheetIds.valid(sheetId);
        repository.ensure(id);
        repository.lockSheet(id);
        Sheet current = repository.find(id);
        Period period = current.periods().stream().filter(p -> p.name().equals(periodName)).findFirst()
                .orElseThrow(() -> new InvalidPeriodException("No period named " + periodName + " on this sheet"));
        if (!repository.allowed(id, "close", user)) {
            throw new InvalidPeriodException("Your role may not close a period");
        }
        if (period.closed() && !period.soft()) {
            throw new InvalidPeriodException("Period " + period.name() + " is already closed");
        }
        if (period.soft()) {
            // closing a soft-closed period fixes its figures afresh, from the live ones
            repository.reopenPeriod(id, period.name());
            current = repository.find(id);
            period = current.periods().stream().filter(p -> p.name().equals(periodName)).findFirst().orElseThrow();
        }
        repository.closePeriod(id, period.name(), new java.math.BigDecimal(period.dueTotal()),
                current.people());
        audit.periodClosed(id, user, period.name(), period.dueTotal());
        sheet.set(repository.find(id));
    }
}
