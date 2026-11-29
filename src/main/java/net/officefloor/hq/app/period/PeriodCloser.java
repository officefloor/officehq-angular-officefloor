package net.officefloor.hq.app.period;

import java.math.BigDecimal;
import net.officefloor.hq.app.claim.Claim;
import net.officefloor.hq.app.claim.ClaimRepository;

/** Closes an open period, fixing its due-total now: shared by a close by hand and the auto close of a today change. */
public final class PeriodCloser {
    private PeriodCloser() {
    }

    /** Closes the open period now as the user, fixing its due-totals; the closed period. */
    public static Period closeNow(Period period, String user, PeriodRepository repository, ClaimRepository claims,
            net.officefloor.hq.app.person.PersonRepository people) throws InvalidPeriodException {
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
        if (!repository.close(period, total, user)) {
            throw new InvalidPeriodException("That period is already closed.");
        }
        perPerson.replaceAll((k, v) -> v.setScale(2));
        repository.fixPersonTotals(period, perPerson);
        return new Period(period.id(), period.sheetId(), period.name(), period.from(), period.to(), true, total, perPerson);
    }

    /** The PERIOD_CLOSED line of a period closed by the user. */
    public static String line(Period period, String user) {
        return "PERIOD_CLOSED sheet=" + period.sheetId() + " by=" + user + " period="
                + period.name() + " total=" + period.closedTotal().toPlainString();
    }
}
