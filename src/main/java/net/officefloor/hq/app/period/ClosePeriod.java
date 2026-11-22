package net.officefloor.hq.app.period;

import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/**
 * Close an open period, fixing its due-total, and each person's due-total for it, as they stand now: the due figures of the claims dated in it
 * that count by the status they had at the end of its last day (a claim without a figure adds nothing). Refused when it is missing or already closed.
 */
public class ClosePeriod {
    public void close(@Val PeriodClose change, PeriodCloser closer, Out<Period> periodOut) throws InvalidPeriodException {
        periodOut.set(closer.close(change.sheetId(), change.user(), change.name()));
    }
}
