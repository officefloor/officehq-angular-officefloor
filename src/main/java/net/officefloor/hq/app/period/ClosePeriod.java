package net.officefloor.hq.app.period;

import net.officefloor.hq.app.rollup.Rollup;
import net.officefloor.plugin.variable.Val;

/**
 * Closes the period, fixing each person's due-total for it, and so its own (their sum), as they are now (later rate changes do not alter it); refuses a period
 * already closed. The closed period goes on.
 */
public class ClosePeriod {
    public Period close(@Val Period period, PeriodRepository repository, Rollup rollup)
            throws InvalidPeriodException {
        if (period.closed()) {
            throw new InvalidPeriodException("Period " + period.name() + " is already closed.");
        }
        java.util.Map<Long, Long> personTotals =
                rollup.periodDueByPerson(period.sheetId(), period.from(), period.to());
        repository.close(period.id(), personTotals);
        return period.closedWith(personTotals);
    }
}
