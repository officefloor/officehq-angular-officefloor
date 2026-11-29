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
        return closeNow(period, user, repository, claims, people, false);
    }

    /** Closes (soft when soft) the period now as the user, fixing its due-totals; the closed period. */
    public static Period closeNow(Period period, String user, PeriodRepository repository, ClaimRepository claims,
            net.officefloor.hq.app.person.PersonRepository people, boolean soft) throws InvalidPeriodException {
        BigDecimal total = BigDecimal.ZERO.setScale(2);
        var today = claims.today(period.sheetId());
        java.util.Map<Long, java.util.List<net.officefloor.hq.app.person.PersonHold>> holds = new java.util.HashMap<>();
        for (var person : people.list(period.sheetId())) holds.put(person.id(), person.liveHolds(today));
        java.util.Map<Long, BigDecimal> perPerson = new java.util.LinkedHashMap<>();
        for (var person : people.list(period.sheetId())) perPerson.put(person.id(), BigDecimal.ZERO.setScale(2));
        var asOf = claims.statusesAsOf(period.sheetId(), period.to());
        for (Claim claim : claims.list(period.sheetId())) {
            var status = asOf.containsKey(claim.id()) ? asOf.get(claim.id()) : claim.status();
            if (!claim.countsAsOf(status, holds.getOrDefault(claim.personId(), java.util.List.of()), today) || claim.dueBy().isBefore(period.from()) || claim.dueBy().isAfter(period.to())) {
                continue;
            }
            BigDecimal figure = claims.due(claim);
            if (figure != null) {
                total = total.add(figure);
                perPerson.merge(claim.personId(), figure, BigDecimal::add);
            }
        }
        total = total.setScale(2);
        if (!repository.close(period, total, user, soft)) {
            throw new InvalidPeriodException("That period is already closed.");
        }
        perPerson.replaceAll((k, v) -> v.setScale(2));
        repository.fixPersonTotals(period, perPerson);
        return new Period(period.id(), period.sheetId(), period.name(), period.from(), period.to(), true, total, perPerson, soft, period.cap());
    }

    /** The PERIOD_CLOSED (PERIOD_SOFT_CLOSED for a soft close) line of a period closed by the user. */
    public static String line(Period period, String user) {
        return (period.soft() ? "PERIOD_SOFT_CLOSED" : "PERIOD_CLOSED") + " sheet=" + period.sheetId() + " by=" + user + " period="
                + period.name() + " total=" + period.closedTotal().toPlainString();
    }
}
