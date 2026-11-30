package net.officefloor.hq.app.period;

import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/** Locks or unlocks the period. */
public class ApplyPeriodLock {
    public void apply(@Val ValidLock request, PeriodRepository repository, Out<Period> out)
            throws InvalidPeriodException {
        if (!repository.setLocked(request.period(), request.lock())) {
            throw new InvalidPeriodException(request.lock() ? "That period is already locked." : "That period is not locked.");
        }
        out.set(request.period());
    }
}
