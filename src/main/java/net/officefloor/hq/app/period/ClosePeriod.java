package net.officefloor.hq.app.period;

import java.math.BigDecimal;
import net.officefloor.hq.app.claim.Claim;
import net.officefloor.hq.app.claim.ClaimRepository;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/**
 * Closes the period, fixing its due-total now: the figures of the claims that count whose date falls
 * in it, leaving out a held person's open claims (a claim with no figure is skipped).
 */
public class ClosePeriod {
    public void close(@Val ValidClose request, PeriodRepository repository, ClaimRepository claims,
            Out<Period> closed) throws InvalidPeriodException {
        Period period = request.period();
        BigDecimal total = BigDecimal.ZERO.setScale(2);
        var held = claims.heldPeople(period.sheetId());
        for (Claim claim : claims.list(period.sheetId())) {
            if (!claim.countsLive(held.contains(claim.personId())) || claim.date().isBefore(period.from()) || claim.date().isAfter(period.to())) {
                continue;
            }
            BigDecimal figure = claims.figure(claim);
            if (figure != null) total = total.add(figure);
        }
        total = total.setScale(2);
        if (!repository.close(period, total, request.user())) {
            throw new InvalidPeriodException("That period is already closed.");
        }
        closed.set(new Period(period.id(), period.sheetId(), period.name(), period.from(), period.to(), true, total));
    }
}
