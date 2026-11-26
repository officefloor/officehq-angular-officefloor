package net.officefloor.hq.app.sheet;

import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import net.officefloor.web.HttpHeaderParameter;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Adds the validated period to the sheet (creating the sheet when never loaded) and publishes the sheet; refused
 * when its name is in use on the sheet or it overlaps another period. The sheet's row is locked first, so two users
 * adding at once cannot both pass the checks.
 */
public class ApplyPeriod {
    public void apply(@PathVariable("sheetId") String sheetId, @Val ValidPeriod period,
            @HttpHeaderParameter(SheetAudit.USER_HEADER) String user, SheetAudit audit, SheetRepository repository,
            Out<Sheet> sheet) throws InvalidSheetIdException, InvalidPeriodException {
        String id = SheetIds.valid(sheetId);
        repository.ensure(id);
        repository.lockSheet(id);
        if (repository.periodNameInUse(id, period.name())) {
            throw new InvalidPeriodException("A period named " + period.name() + " is already on the sheet");
        }
        String overlap = repository.overlappingPeriod(id, period.from(), period.to());
        if (overlap != null) {
            throw new InvalidPeriodException("The dates overlap period " + overlap);
        }
        repository.addPeriod(id, period.name(), period.from(), period.to(), period.cap());
        audit.periodAdded(id, user, period.name(), period.from(), period.to(), period.cap());
        sheet.set(repository.find(id));
    }
}
