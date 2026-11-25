package net.officefloor.hq.app.sheet;

import net.officefloor.plugin.variable.Out;
import net.officefloor.web.HttpHeaderParameter;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Soft-closes a period of the sheet, fixing its due-total and every person's figure for it as they are now, while
 * claims dated inside it can still be added and changed, and publishes the sheet; refused when the sheet has no such
 * period, the user's role may not close a period, or it is already closed or soft-closed. The sheet's row is locked
 * first, so two users soft-closing at once cannot both soft-close it.
 */
public class SoftClosePeriod {
    public void softClose(@PathVariable("sheetId") String sheetId, @PathVariable("periodName") String periodName,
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
        if (period.closed()) {
            throw new InvalidPeriodException("Period " + period.name() + " is already "
                    + (period.soft() ? "soft-closed" : "closed"));
        }
        repository.closePeriod(id, period.name(), new java.math.BigDecimal(period.dueTotal()), current.people(), true);
        audit.periodSoftClosed(id, user, period.name(), period.dueTotal());
        sheet.set(repository.find(id));
    }
}
