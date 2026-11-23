package net.officefloor.hq.app.claim;

import net.officefloor.hq.app.period.PeriodRepository;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/** Hold the sheet for the rest of the request, before its claim is read: two users locking or
 *  unlocking the same claim at once are then taken one at a time, each seeing the other's lock. */
public class HoldSheet {

    public void hold(@Val Sheet sheet, PeriodRepository periods) {
        periods.lockSheet(sheet.getId());
    }
}
