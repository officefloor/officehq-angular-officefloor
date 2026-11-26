package net.officefloor.hq.app.sheet;

import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import net.officefloor.web.HttpHeaderParameter;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Adds the validated void reason to the end of the sheet's list (creating the sheet when never loaded) and publishes
 * the sheet; refused when the reason is already on the list. The sheet's row is locked first, so two users adding the
 * same reason at once cannot both pass the check.
 */
public class ApplyVoidReason {
    public void apply(@PathVariable("sheetId") String sheetId, @Val ValidVoidReason reason,
            @HttpHeaderParameter(SheetAudit.USER_HEADER) String user, SheetAudit audit, SheetRepository repository,
            Out<Sheet> sheet) throws InvalidSheetIdException, InvalidVoidReasonException {
        String id = SheetIds.valid(sheetId);
        repository.ensure(id);
        repository.lockSheet(id);
        if (repository.voidReasons(id).contains(reason.reason())) {
            throw new InvalidVoidReasonException(reason.reason() + " is already a void reason");
        }
        repository.addVoidReason(id, reason.reason());
        audit.voidReasonAdded(id, user, reason.reason());
        sheet.set(repository.find(id));
    }
}
