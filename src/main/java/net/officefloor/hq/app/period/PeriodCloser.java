package net.officefloor.hq.app.period;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.claim.Claim;
import net.officefloor.hq.app.claim.ClaimRepository;
import net.officefloor.hq.app.claim.ClaimStatus;
import net.officefloor.hq.app.claim.Dues;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.pool.PoolCuts;
import net.officefloor.hq.app.rate.RateRepository;
import net.officefloor.hq.app.setting.SettingsRepository;
import net.officefloor.hq.app.sheet.SheetRepository;
import org.springframework.stereotype.Service;

/**
 * Close an open period, fixing its due-total, and each person's due-total for it, as they stand now: the due figures of the claims whose due-by falls in it
 * that count by the status they had at the end of its last day (a claim without a figure adds nothing). Refused when the user's role may not
 * close (a close by hand only: the auto close follows the sheet's today, whoever changed it), or it is missing or already closed. Used by a close by hand and by the auto close when the sheet's today passes a period's grace days.
 */
@Service
public class PeriodCloser {

    private final PeriodRepository periods;
    private final ClaimRepository claims;
    private final PersonRepository people;
    private final RateRepository rates;
    private final SettingsRepository settings;
    private final SheetRepository sheets;
    private final Audit audit;
    private final PoolCuts poolCuts;

    public PeriodCloser(PeriodRepository periods, ClaimRepository claims, PersonRepository people, RateRepository rates,
            SettingsRepository settings, SheetRepository sheets, Audit audit, PoolCuts poolCuts) {
        this.poolCuts = poolCuts;
        this.periods = periods;
        this.claims = claims;
        this.people = people;
        this.rates = rates;
        this.settings = settings;
        this.sheets = sheets;
        this.audit = audit;
    }

    /** Close the period by hand. */
    public Period close(String sheetId, String user, String name) throws InvalidPeriodException {
        return close(sheetId, user, name, false);
    }

    /** Close the period; {@code auto} marks a close made by a change of the sheet's today. */
    public Period close(String sheetId, String user, String name, boolean auto) throws InvalidPeriodException {
        return close(sheetId, user, name, auto, false);
    }

    /**
     * Soft-close an open period by hand: its figures are fixed as a close fixes them, but claims dated in it can still change.
     * Refused as a close is, and when it is already soft-closed.
     */
    public Period softClose(String sheetId, String user, String name) throws InvalidPeriodException {
        return close(sheetId, user, name, false, true);
    }

    private Period close(String sheetId, String user, String name, boolean auto, boolean soft) throws InvalidPeriodException {
        periods.lockSheet(sheetId);
        if (!auto && !settings.permits(sheetId, "close", user)) {
            throw new InvalidPeriodException("Your role may not close a period on this sheet");
        }
        Period period = periods.find(sheetId, name)
                .orElseThrow(() -> new InvalidPeriodException("No period named " + name + " is on the sheet"));
        if (period.closed()) {
            throw new InvalidPeriodException("The period " + period.name() + " is already closed");
        }
        if (soft && period.soft()) {
            throw new InvalidPeriodException("The period " + period.name() + " is already soft-closed");
        }
        Map<Long, Person> personOf = new HashMap<>();
        Map<Long, BigDecimal> personTotals = new LinkedHashMap<>();
        for (Person p : people.list(sheetId)) {
            personOf.put(p.id(), p);
            personTotals.put(p.id(), BigDecimal.ZERO.setScale(2));
        }
        var floor = settings.floor(sheetId);
        java.time.LocalDate today = sheets.find(sheetId).orElseThrow().today();
        Dues.Late late = settings.late(sheetId, today);
        BigDecimal total = BigDecimal.ZERO.setScale(2);
        for (Claim c : claims.list(sheetId)) {
            Person person = personOf.get(c.personId());
            // Open claims a hold covers, or of a person retired by today, leave the period's figures as they leave every live total.
            if (person == null || !period.contains(c.periodDate()) || !Dues.countsAsOf(c, period.to(), person.leftOutLive(today))) {
                continue;
            }
            BigDecimal due = Dues.due(c, rates.findOn(sheetId, person.gradeOn(c.date()), c.date(), c.id()).orElse(null), floor, late);
            if (due != null) {
                total = total.add(due);
                personTotals.merge(person.id(), due, BigDecimal::add);
            }
        }
        // Each person's carried figure: their counting claims of a period ending before this one starts, still OPEN or
        // PENDING at the end of its last day (as the screen shows it live).
        Map<Long, BigDecimal> personCarried = new LinkedHashMap<>();
        for (Long id : personOf.keySet()) {
            personCarried.put(id, BigDecimal.ZERO.setScale(2));
        }
        List<Period> all = periods.list(sheetId);
        for (Claim c : claims.list(sheetId)) {
            Person person = personOf.get(c.personId());
            if (person == null) {
                continue;
            }
            Period own = all.stream().filter(p -> p.contains(c.periodDate())).findFirst().orElse(null);
            if (own == null || !own.to().isBefore(period.from())) {
                continue;
            }
            ClaimStatus status = Dues.statusAsOf(c, period.to());
            if (status != ClaimStatus.OPEN && status != ClaimStatus.PENDING) {
                continue;
            }
            if (!Dues.countsAsOf(c, period.to(), person.leftOutLive(today))) {
                continue;
            }
            BigDecimal due = Dues.due(c, rates.findOn(sheetId, person.gradeOn(c.date()), c.date(), c.id()).orElse(null), floor, late);
            if (due != null) {
                personCarried.merge(person.id(), due, BigDecimal::add);
            }
        }
        // Opening balances pasted for this period add to the carried figure.
        periods.openings(sheetId).getOrDefault(period.name(), Map.of()).forEach((id, amount) -> {
            if (personOf.containsKey(id)) {
                personCarried.merge(id, amount, BigDecimal::add);
            }
        });
        if (!periods.close(sheetId, period.name(), total, personTotals, personCarried, soft)) {
            throw new InvalidPeriodException("The period " + period.name() + " is already closed");
        }
        // Every pool member's cut for the period is fixed as it stands at this moment.
        periods.fixPoolCuts(sheetId, period.name(), poolCuts.now(sheetId));
        Period closed = periods.find(sheetId, period.name()).orElseThrow();
        audit.record((soft ? "PERIOD_SOFT_CLOSED" : "PERIOD_CLOSED") + " sheet=" + sheetId + " by=" + user
                + " period=" + closed.name() + " total=" + closed.closedTotal().toPlainString() + (auto ? " auto=yes" : ""));
        return closed;
    }

    /**
     * Close, in order of their to-dates, every open period whose to-date plus the sheet's grace days is before {@code today}
     * (none when the grace days are blank). A period the close would refuse is left open; a soft-closed period keeps the
     * figures fixed when it was soft-closed and is closed by hand only.
     */
    public void autoClose(String sheetId, String user, LocalDate today) {
        var grace = settings.graceDays(sheetId);
        if (grace.isEmpty()) {
            return;
        }
        var due = periods.list(sheetId).stream()
                .filter(p -> !p.closed() && !p.soft() && p.to().plusDays(grace.get()).isBefore(today))
                .sorted(java.util.Comparator.comparing(Period::to).thenComparing(Period::name))
                .toList();
        for (Period p : due) {
            try {
                close(sheetId, user, p.name(), true);
            } catch (InvalidPeriodException refused) {
                // a close by hand would be refused too: it stays open
            }
        }
    }
}
