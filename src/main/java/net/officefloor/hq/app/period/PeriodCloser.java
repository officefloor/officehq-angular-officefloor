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
 * at its end) and each person's due-total for it as they are now. Used by a close by hand and by the
 * auto close of a today change.
 */
@Service
public class PeriodCloser {

    private final PeriodStore store;
    private final ClaimStore claims;
    private final PersonStore people;

    public PeriodCloser(PeriodStore store, ClaimStore claims, PersonStore people) {
        this.store = store;
        this.claims = claims;
        this.people = people;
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
        return store.close(sheet, period, total, personTotals, soft);
    }
}
