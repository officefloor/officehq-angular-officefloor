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
            net.officefloor.hq.app.person.PersonRepository people, net.officefloor.hq.app.pool.PoolRepository pools)
            throws InvalidPeriodException {
        return closeNow(period, user, repository, claims, people, pools, false);
    }

    /** Closes (soft when soft) the period now as the user, fixing its due-totals and every pool member's cut; the closed period. */
    public static Period closeNow(Period period, String user, PeriodRepository repository, ClaimRepository claims,
            net.officefloor.hq.app.person.PersonRepository people, net.officefloor.hq.app.pool.PoolRepository pools,
            boolean soft) throws InvalidPeriodException {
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
        java.util.Map<Long, BigDecimal> carried = carried(period, today, holds, repository, claims);
        if (!repository.close(period, total, user, soft)) {
            throw new InvalidPeriodException("That period is already closed.");
        }
        perPerson.replaceAll((k, v) -> v.setScale(2));
        repository.fixPersonTotals(period, perPerson, carried);
        pools.fixCuts(period.sheetId(), period.id());
        return new Period(period.id(), period.sheetId(), period.name(), period.from(), period.to(), true, total, perPerson,
                soft, period.cap(), carried);
    }

    /**
     * Each person's carried figure for the period now (everyone on the sheet, 0.00 when nothing is
     * carried): the due of the person's claims that count whose due-by falls in a period ending before
     * this one starts and that were still OPEN or PENDING at the end of this period's last day, by the
     * status log (a claim with no figure is skipped).
     */
    private static java.util.Map<Long, BigDecimal> carried(Period period, java.time.LocalDate today,
            java.util.Map<Long, java.util.List<net.officefloor.hq.app.person.PersonHold>> holds,
            PeriodRepository repository, ClaimRepository claims) {
        java.util.Map<Long, BigDecimal> carried = new java.util.LinkedHashMap<>();
        for (Long person : holds.keySet()) carried.put(person, BigDecimal.ZERO.setScale(2));
        var periods = repository.list(period.sheetId());
        var asOf = claims.statusesAsOf(period.sheetId(), period.to());
        for (Claim claim : claims.list(period.sheetId())) {
            Period own = null;
            for (Period p : periods) {
                if (!claim.dueBy().isBefore(p.from()) && !claim.dueBy().isAfter(p.to())) {
                    own = p;
                    break;
                }
            }
            if (own == null || !own.to().isBefore(period.from())) continue;
            var status = asOf.containsKey(claim.id()) ? asOf.get(claim.id()) : claim.status();
            if (status == null || !status.isOpen()
                    || !claim.countsAsOf(status, holds.getOrDefault(claim.personId(), java.util.List.of()), today)) {
                continue;
            }
            BigDecimal figure = claims.due(claim);
            if (figure != null) carried.merge(claim.personId(), figure, BigDecimal::add);
        }
        repository.openingsOf(period.sheetId()).getOrDefault(period.id(), java.util.Map.of())
                .forEach((person, amount) -> {
                    if (carried.containsKey(person)) carried.merge(person, amount, BigDecimal::add);
                });
        carried.replaceAll((k, v) -> v.setScale(2));
        return carried;
    }

    /** The PERIOD_CLOSED (PERIOD_SOFT_CLOSED for a soft close) line of a period closed by the user. */
    public static String line(Period period, String user) {
        return (period.soft() ? "PERIOD_SOFT_CLOSED" : "PERIOD_CLOSED") + " sheet=" + period.sheetId() + " by=" + user + " period="
                + period.name() + " total=" + period.closedTotal().toPlainString();
    }
}
