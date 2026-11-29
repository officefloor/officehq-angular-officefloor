package net.officefloor.hq.app.period;

import java.math.BigDecimal;
import net.officefloor.hq.app.claim.Claim;
import net.officefloor.hq.app.claim.ClaimRepository;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/**
 * Closes the period, fixing its due-total now: the figures of the claims that count whose date falls
 * in it, each counted by the status its log records at the end of the period's last day (a claim added
 * after then not at all) at its due now, leaving out open claims dated within a hold of their person (unless a statement binds them) and claims deferred on the sheet's today (a claim with no figure is skipped).
 */
public class ClosePeriod {
    public void close(@Val ValidClose request, PeriodRepository repository, ClaimRepository claims,
            net.officefloor.hq.app.person.PersonRepository people,
            Out<Period> closed) throws InvalidPeriodException {
        Period period = request.period();
        BigDecimal total = BigDecimal.ZERO.setScale(2);
        var holds = people.holdsBySheet(period.sheetId());
        var today = claims.today(period.sheetId());
        java.util.Map<Long, BigDecimal> perPerson = new java.util.LinkedHashMap<>();
        for (var person : people.list(period.sheetId())) perPerson.put(person.id(), BigDecimal.ZERO.setScale(2));
        var asOf = claims.statusesAsOf(period.sheetId(), period.to());
        for (Claim claim : claims.list(period.sheetId())) {
            var status = asOf.containsKey(claim.id()) ? asOf.get(claim.id()) : claim.status();
            if (!claim.countsAsOf(status, holds.getOrDefault(claim.personId(), java.util.List.of()), today) || claim.date().isBefore(period.from()) || claim.date().isAfter(period.to())) {
                continue;
            }
            BigDecimal figure = claims.due(claim);
            if (figure != null) {
                total = total.add(figure);
                perPerson.merge(claim.personId(), figure, BigDecimal::add);
            }
        }
        total = total.setScale(2);
        if (!repository.close(period, total, request.user())) {
            throw new InvalidPeriodException("That period is already closed.");
        }
        perPerson.replaceAll((k, v) -> v.setScale(2));
        repository.fixPersonTotals(period, perPerson);
        closed.set(new Period(period.id(), period.sheetId(), period.name(), period.from(), period.to(), true, total, perPerson));
    }
}
