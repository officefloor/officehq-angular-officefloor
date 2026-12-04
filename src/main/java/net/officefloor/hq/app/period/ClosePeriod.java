package net.officefloor.hq.app.period;

import net.officefloor.hq.app.rollup.Rollup;
import net.officefloor.plugin.variable.Val;

/**
 * Closes the period, fixing its due-total as it is now (later rate changes do not alter it); refuses a period
 * already closed. The closed period goes on.
 */
public class ClosePeriod {
    public Period close(@Val Period period, PeriodRepository repository, Rollup rollup)
            throws InvalidPeriodException {
        if (period.closed()) {
            throw new InvalidPeriodException("Period " + period.name() + " is already closed.");
        }
        long total = rollup.periodDue(period.sheetId(), period.from(), period.to());
        repository.close(period.id(), total);
        return period.closedWith(total);
    }
}
