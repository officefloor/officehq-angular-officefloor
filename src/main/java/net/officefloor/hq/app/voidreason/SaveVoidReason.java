package net.officefloor.hq.app.voidreason;

import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/** Adds the reason to the sheet's list; refuses (writing nothing) one already on it. The reason goes on. */
public class SaveVoidReason {
    public VoidReason save(@Val ValidVoidReason request, @Val Sheet sheet, VoidReasonRepository repository)
            throws InvalidVoidReasonException {
        if (!repository.add(sheet.id(), request.reason())) {
            throw new InvalidVoidReasonException("\"" + request.reason() + "\" is already a void reason on the sheet.");
        }
        return new VoidReason(sheet.id(), request.reason());
    }
}
