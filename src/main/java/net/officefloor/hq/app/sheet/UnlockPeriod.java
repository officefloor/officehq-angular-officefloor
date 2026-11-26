package net.officefloor.hq.app.sheet;

import net.officefloor.plugin.variable.Out;
import net.officefloor.web.HttpHeaderParameter;
import org.springframework.web.bind.annotation.PathVariable;

/** Unlocks a period of the sheet (stewards only) and publishes the sheet; see {@link PeriodLocking}. */
public class UnlockPeriod {
    public void unlock(@PathVariable("sheetId") String sheetId, @PathVariable("periodName") String periodName,
            @HttpHeaderParameter(SheetAudit.USER_HEADER) String user, SheetAudit audit, SheetRepository repository,
            Out<Sheet> sheet) throws InvalidSheetIdException, InvalidPeriodException {
        sheet.set(PeriodLocking.apply(sheetId, periodName, user, false, audit, repository));
    }
}
