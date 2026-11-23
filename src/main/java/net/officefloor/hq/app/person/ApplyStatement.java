package net.officefloor.hq.app.person;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.rollup.Rollup;
import net.officefloor.hq.app.claim.Claim;
import net.officefloor.hq.app.claim.ClaimRepository;
import net.officefloor.hq.app.claim.Dues;
import net.officefloor.hq.app.history.SheetHistory;
import net.officefloor.hq.app.pool.PoolCuts;
import net.officefloor.hq.app.rate.RateRepository;
import net.officefloor.hq.app.setting.SettingsRepository;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Take the person's statement: record their due-total now (late charges included), bind each of their
 * claims that counts live (an open claim dated within one of its person's holds, and not yet bound, does not) to the due it shows now — late charge
 * and floor included, so it no longer follows the sheet's today (a claim already bound keeps its bound due) — and release (make live again) each that does not.
 */
public class ApplyStatement {
    public void apply(@PathVariable("personId") String personId, @Val StatementChange change,
            PersonRepository people, ClaimRepository claims, RateRepository rates, SheetRepository sheets,
            SettingsRepository settings, SheetHistory history, Audit audit, Rollup rollup, PoolCuts poolCuts, Out<Person> personOut)
            throws PersonNotFoundException, InvalidPersonException {
        long id;
        try {
            id = Long.parseLong(personId.trim());
        } catch (NumberFormatException e) {
            throw new PersonNotFoundException(personId);
        }
        Person person = people.find(change.sheetId(), id).orElseThrow(() -> new PersonNotFoundException(personId));
        if (change.asOf() != null) {
            applyAsOf(person, change, people, claims, history, audit, rollup);
            personOut.set(people.find(change.sheetId(), id).orElseThrow());
            return;
        }
        LocalDate today = sheets.find(change.sheetId()).orElseThrow().today();
        var floor = settings.floor(change.sheetId());
        List<Claim> theirs = claims.listForPerson(change.sheetId(), id);
        Dues.Late late = settings.late(change.sheetId(), today);
        BigDecimal own = Dues.totalFor(theirs, person.leftOutLive(today), today,
                (c, date) -> rates.findOn(change.sheetId(), person.gradeOn(date), date, c == null ? null : c.id()).orElse(null), floor,
                late, date -> !person.gradeOn(date).equals(person.gradeOn(today)));
        // shared claims move the due-total as the rollup counts them: a holder's part added, the owner's given away
        BigDecimal part = Rollup.shareParts(people.list(change.sheetId()), claims.list(change.sheetId()), today,
                rates.book(change.sheetId()), floor, late).get(id);
        if (part != null && (own != null || part.signum() > 0)) {
            own = (own == null ? BigDecimal.ZERO.setScale(2) : own).add(part);
        }
        BigDecimal total = Dues.capped(own, settings.capOn(change.sheetId()).apply(Dues.latestCounted(theirs, person.leftOutLive(today))),
                poolCuts.personTotals(change.sheetId()).getOrDefault(id, BigDecimal.ZERO));
        Rollup.Snapshot before = rollup.snapshot(change.sheetId());
        int counted = 0;
        for (Claim c : theirs) {
            if (Dues.countsLive(c, person.leftOutLive(today))) {
                claims.bind(change.sheetId(), c.id(),
                        Dues.due(c, rates.findOn(change.sheetId(), person.gradeOn(c.date()), c.date(), c.id()).orElse(null), floor, late));
                counted++;
            } else if (c.stated()) {
                claims.unbind(change.sheetId(), c.id());
            }
        }
        people.recordStatement(change.sheetId(), id, total, today);
        audit.record("STATEMENT sheet=" + change.sheetId() + " by=" + change.user() + " name=" + person.name()
                + " due-total=" + (total == null ? "n/a" : total.toPlainString()) + " claims=" + counted);
        rollup.record(change.sheetId(), change.user(), before);
        personOut.set(people.find(change.sheetId(), id).orElseThrow());
    }

    /**
     * Take the statement as of a past date: the person's claims that counted at the end of it, by the store as it stood
     * then (every change made while the sheet's today was on or before it), are bound to their figures then, with that
     * date standing in for the sheet's today; every other claim of theirs is released. Refused when the person was not
     * on the sheet then.
     */
    private static void applyAsOf(Person person, StatementChange change, PersonRepository people, ClaimRepository claims,
            SheetHistory history, Audit audit, Rollup rollup) throws InvalidPersonException {
        String sheetId = change.sheetId();
        LocalDate date = change.asOf();
        history.capture(sheetId); // the changes made under the sheet's today so far
        SheetHistory.Past past = history.asOf(sheetId, date);
        Person then = past.people().get(person.id());
        if (then == null) {
            throw new InvalidPersonException(person.name() + " was not on the sheet on " + date);
        }
        List<Claim> theirsThen = past.claimsOf(person.id());
        Dues.Late late = past.late();
        var floor = past.floor();
        BigDecimal total = Dues.capped(Dues.total(theirsThen, then.leftOutLive(date), date,
                on -> past.rateOn(then.gradeOn(on), on), floor, late,
                on -> !then.gradeOn(on).equals(then.gradeOn(date))), past.capOn(Dues.latestCounted(theirsThen, then.leftOutLive(date))));
        Map<Long, Claim> counted = new HashMap<>();
        for (Claim c : theirsThen) {
            if (Dues.countsLive(c, then.leftOutLive(date))) {
                counted.put(c.id(), c);
            }
        }
        Rollup.Snapshot before = rollup.snapshot(sheetId);
        for (Claim c : claims.listForPerson(sheetId, person.id())) {
            Claim was = counted.get(c.id());
            if (was != null) {
                claims.bind(sheetId, c.id(), Dues.due(was, past.rateOn(then.gradeOn(was.date()), was.date()), floor, late));
            } else if (c.stated()) {
                claims.unbind(sheetId, c.id());
            }
        }
        people.recordStatement(sheetId, person.id(), total, date);
        audit.record("STATEMENT sheet=" + sheetId + " by=" + change.user() + " name=" + person.name()
                + " due-total=" + (total == null ? "n/a" : total.toPlainString()) + " claims=" + counted.size()
                + " asof=" + date);
        rollup.record(sheetId, change.user(), before);
    }
}
