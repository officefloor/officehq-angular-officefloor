package net.officefloor.hq.app.period;

import net.officefloor.hq.app.claim.ClaimRepository;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/**
 * Closes the period, fixing its due-total now: the figures of the claims that count whose date falls
 * in it, each counted by the status its log records at the end of the period's last day (a claim added
 * after then not at all) at its due now, leaving out open claims of a person whose retirement is reached (unless a statement binds them) and claims deferred on the sheet's today (a claim with no figure is skipped).
 */
public class ClosePeriod {
    public void close(@Val ValidClose request, PeriodRepository repository, ClaimRepository claims,
            net.officefloor.hq.app.person.PersonRepository people, net.officefloor.hq.app.pool.PoolRepository pools,
            Out<Period> closed) throws InvalidPeriodException {
        closed.set(PeriodCloser.closeNow(request.period(), request.user(), repository, claims, people, pools, request.soft()));
    }
}
