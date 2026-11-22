package net.officefloor.hq.app.period;

import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/**
 * Soft-close an open period: its due-total, and each person's due-total for it, are fixed as a close fixes them, but claims
 * dated in it can still be added, edited, opened, settled and voided. Refused as a close is, and when it is already soft-closed.
 */
public class SoftClosePeriod {
    public void softClose(@Val PeriodClose change, PeriodCloser closer, Out<Period> periodOut) throws InvalidPeriodException {
        periodOut.set(closer.softClose(change.sheetId(), change.user(), change.name()));
    }
}
