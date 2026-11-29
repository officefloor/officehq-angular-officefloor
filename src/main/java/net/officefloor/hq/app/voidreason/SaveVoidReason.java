package net.officefloor.hq.app.voidreason;

import net.officefloor.plugin.variable.Val;

/** Stores the new void reason. */
public class SaveVoidReason {
    public void save(@Val ValidVoidReason reason, VoidReasonRepository repository) {
        repository.add(reason.sheetId(), reason.reason(), reason.user());
    }
}
