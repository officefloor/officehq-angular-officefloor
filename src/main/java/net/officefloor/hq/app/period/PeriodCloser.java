package net.officefloor.hq.app.period;

import java.math.BigDecimal;
import java.time.LocalDate;
import net.officefloor.hq.app.claim.Claim;
import net.officefloor.hq.app.claim.ClaimStatus;
import net.officefloor.hq.app.claim.ClaimStore;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.person.PersonStore;
import org.springframework.stereotype.Service;

/**
 * Closes a period: fixes its due-total (the figures of the claims due in it counted by their status
 * at its end), each person's due-total for it as they are now, and the pools (so each member's cut for it). Used by a close by hand and by the
 * auto close of a today change.
 */
@Service
public class PeriodCloser {

    private final PeriodStore store;
    private final ClaimStore claims;
    private final PersonStore people;
    private final net.officefloor.hq.app.pool.PoolSnapshots pools;

    public PeriodCloser(PeriodStore store, ClaimStore claims, PersonStore people,
            net.officefloor.hq.app.pool.PoolSnapshots pools) {
        this.store = store;
        this.claims = claims;
        this.people = people;
        this.pools = pools;
    }

    /** Close the period (already locked for closing) and answer with it closed. */
    public Period close(String sheet, Period period) {
        return close(sheet, period, false);
    }

    /** Close (soft: soft-close) the period, already locked for closing, and answer with it. */
    public Period close(String sheet, Period period, boolean soft) {
        LocalDate from = LocalDate.parse(period.from());
        LocalDate to = LocalDate.parse(period.to());
        java.util.Map<Long, Person> onSheet = new java.util.HashMap<>();
        java.util.Map<Long, BigDecimal> personTotals = new java.util.TreeMap<>();
        for (Person p : people.list(sheet)) {
            onSheet.put(p.id(), p);
            personTotals.put(p.id(), BigDecimal.ZERO.setScale(2));
        }
        BigDecimal total = BigDecimal.ZERO.setScale(2);
        String today = claims.today(sheet).toString();
        for (Claim c : claims.list(sheet)) {
            LocalDate date = LocalDate.parse(c.dueBy()); // a claim belongs to the period of its due-by
            Person person = onSheet.get(c.personId());
            if (person == null || !ClaimStatus.countsAtEnd(c, person, today, period.to()) || date.isBefore(from) || date.isAfter(to)) {
                continue;
            }
            BigDecimal figure = claims.shown(sheet, c);
            if (figure != null) {
                total = total.add(figure);
                personTotals.merge(c.personId(), figure, BigDecimal::add);
            }
        }
        // every pool member's cut for the period is fixed as it stands at this moment
        pools.fix(sheet, period.name());
        return store.close(sheet, period, total, personTotals, carried(sheet, period, onSheet, today), soft);
    }

    /**
     * Each person's carried figure for the period as it shows now: the dues of their counted claims that
     * belong (by due-by) to a period ending before this one starts and were still OPEN or PENDING at its end,
     * plus their opening figure pasted for it.
     */
    private java.util.Map<Long, BigDecimal> carried(String sheet, Period period, java.util.Map<Long, Person> onSheet,
            String today) {
        java.util.Map<Long, BigDecimal> carried = new java.util.TreeMap<>();
        for (Long id : onSheet.keySet()) {
            carried.put(id, BigDecimal.ZERO.setScale(2));
        }
        java.util.List<Period> all = store.list(sheet);
        // opening figures pasted for the period add to it
        for (java.util.Map.Entry<Long, String> o : store.openings(sheet).getOrDefault(period.name(), java.util.Map.of())
                .entrySet()) {
            if (onSheet.containsKey(o.getKey())) {
                carried.merge(o.getKey(), new BigDecimal(o.getValue()), BigDecimal::add);
            }
        }
        for (Claim c : claims.list(sheet)) {
            Person person = onSheet.get(c.personId());
            if (person == null) {
                continue;
            }
            Period own = null;
            for (Period p : all) {
                if (p.from().compareTo(c.dueBy()) <= 0 && p.to().compareTo(c.dueBy()) >= 0) {
                    own = p;
                    break;
                }
            }
            if (own == null || own.to().compareTo(period.from()) >= 0) {
                continue;
            }
            if (!ClaimStatus.open(ClaimStatus.statusAt(c, period.to()))
                    || !ClaimStatus.countsAtEnd(c, person, today, period.to())) {
                continue;
            }
            BigDecimal figure = claims.shown(sheet, c);
            if (figure != null) {
                carried.merge(c.personId(), figure, BigDecimal::add);
            }
        }
        return carried;
    }
}
