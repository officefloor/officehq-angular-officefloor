package net.officefloor.hq.app.sheet;

import net.officefloor.plugin.variable.Out;
import net.officefloor.web.HttpHeaderParameter;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Reopens a closed period of the sheet, making its due-total live again, and publishes the sheet; refused when the
 * user is not a steward of the sheet, the sheet has no such period, or it is not closed. The sheet's row is locked
 * first, so two users reopening at once cannot both reopen it.
 */
public class ReopenPeriod {
    public void reopen(@PathVariable("sheetId") String sheetId, @PathVariable("periodName") String periodName,
            @HttpHeaderParameter(SheetAudit.USER_HEADER) String user, SheetAudit audit, SheetRepository repository,
            Out<Sheet> sheet) throws InvalidSheetIdException, InvalidPeriodException {
        String id = SheetIds.valid(sheetId);
        repository.ensure(id);
        repository.lockSheet(id);
        Period period = repository.find(id).periods().stream().filter(p -> p.name().equals(periodName)).findFirst()
                .orElseThrow(() -> new InvalidPeriodException("No period named " + periodName + " on this sheet"));
        if (!repository.allowed(id, "reopen", user)) {
            throw new InvalidPeriodException("Your role may not reopen a period");
        }
        if (period.locked()) {
            throw new InvalidPeriodException("Period " + period.name() + " is locked");
        }
        if (!period.closed()) {
            throw new InvalidPeriodException("Period " + period.name() + " is not closed");
        }
        repository.reopenPeriod(id, period.name());
        audit.periodReopened(id, user, period.name());
        sheet.set(repository.find(id));
    }
}
