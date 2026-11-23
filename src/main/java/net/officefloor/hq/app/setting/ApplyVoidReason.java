package net.officefloor.hq.app.setting;

import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Val;

/** Put the reason on the sheet's list of void reasons; a reason already on it is refused. */
public class ApplyVoidReason {

    public void apply(@Val VoidReason reason, @Val Sheet sheet, SheetRepository sheets) throws InvalidSettingException {
        if (!sheet.addVoidReason(reason.reason())) {
            throw new InvalidSettingException("\"" + reason.reason() + "\" is already a void reason.");
        }
        sheets.saveAndFlush(sheet); // one added at once by another user fails here, before anything is audited
    }
}
