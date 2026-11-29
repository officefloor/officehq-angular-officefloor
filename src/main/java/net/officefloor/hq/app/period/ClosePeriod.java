package net.officefloor.hq.app.period;

import java.math.BigDecimal;
import net.officefloor.hq.app.claim.Claim;
import net.officefloor.hq.app.claim.ClaimRepository;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/**
 * Closes the period, fixing its due-total now: the figures of the claims that count whose date falls
 * in it, leaving out open claims dated within a hold of their person (unless a statement binds them) (a claim with no figure is skipped).
 */
public class ClosePeriod {
    public void close(@Val ValidClose request, PeriodRepository repository, ClaimRepository claims,
            net.officefloor.hq.app.person.PersonRepository people,
            Out<Period> closed) throws InvalidPeriodException {
        Period period = request.period();
        BigDecimal total = BigDecimal.ZERO.setScale(2);
        var holds = people.holdsBySheet(period.sheetId());
        for (Claim claim : claims.list(period.sheetId())) {
            if (!claim.countsLive(holds.getOrDefault(claim.personId(), java.util.List.of())) || claim.date().isBefore(period.from()) || claim.date().isAfter(period.to())) {
                continue;
            }
            BigDecimal figure = claims.due(claim);
            if (figure != null) total = total.add(figure);
        }
        total = total.setScale(2);
        if (!repository.close(period, total, request.user())) {
            throw new InvalidPeriodException("That period is already closed.");
        }
        closed.set(new Period(period.id(), period.sheetId(), period.name(), period.from(), period.to(), true, total));
    }
}
