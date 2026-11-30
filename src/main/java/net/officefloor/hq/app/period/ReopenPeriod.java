package net.officefloor.hq.app.period;

import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/** Reopens the closed period: its fixed due-total is dropped, so its due-total and its pool members' cuts are live again. */
public class ReopenPeriod {
    public void reopen(@Val ValidReopen request, PeriodRepository repository,
            net.officefloor.hq.app.pool.PoolRepository pools, Out<Period> reopened)
            throws InvalidPeriodException {
        Period period = request.period();
        if (!repository.reopen(period, request.user())) {
            throw new InvalidPeriodException("That period is not closed.");
        }
        pools.unfixCuts(period.id());
        reopened.set(new Period(period.id(), period.sheetId(), period.name(), period.from(), period.to(), false, null, java.util.Map.of(), false, period.cap()));
    }
}
