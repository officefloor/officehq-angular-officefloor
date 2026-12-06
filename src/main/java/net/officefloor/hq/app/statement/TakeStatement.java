package net.officefloor.hq.app.statement;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.officefloor.hq.app.history.SheetHistory;
import net.officefloor.hq.app.history.SheetSnapshot;
import net.officefloor.hq.app.claim.Claim;
import net.officefloor.hq.app.claim.ClaimRepository;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.rate.Rate;
import net.officefloor.hq.app.rate.RateRepository;
import net.officefloor.hq.app.setting.SettingsRepository;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Val;

/**
 * Takes the person's statement on the sheet's today: works out their due-total as it is now (the sum of their
 * counting claims' figures; n/a when their grade has no rate today and no claim keeps a figure), binds every
 * counting claim to its due as shown now (late charge and floor included: while bound it no longer follows the
 * sheet's today; a claim already bound keeps the figure it was bound to) and unbinds the rest (a claim deferred past today among them), and records the statement on the person.
 * <p>
 * Taken as of a date (on or before the sheet's today; a later one is refused), it works from the sheet as it
 * stood at the end of that date (every change made while the sheet's today was on or before it, none made later;
 * refused when the person was not on the sheet then), with that date standing in for the sheet's today in every
 * figure: it binds the claims of theirs that counted then to their dues as shown then, unbinds every
 * other claim of theirs, and records the statement on that date.
 */
public class TakeStatement {
    public Statement apply(@Val Person loaded, @Val StatementAsOf asOf, PersonRepository people,
            ClaimRepository claims, RateRepository rateStore, SheetRepository sheets, SettingsRepository settings,
            SheetHistory history) throws StatementRefusedException {
        people.lock(loaded.id());
        Person person = people.find(loaded.sheetId(), loaded.id());
        LocalDate today = sheets.today(person.sheetId());
        if (asOf.date() != null) {
            return asOf(person, asOf.date(), today, people, claims, history);
        }
        List<Rate> rates = rateStore.effective(person.sheetId());
        LocalDate policy = settings.policyDate(person.sheetId(), today);
        long total = 0;
        boolean kept = false;
        int counted = 0;
        LocalDate latest = null;
        List<Claim> personClaims = claims.listForPerson(person.sheetId(), person.id());
        for (Claim c : personClaims) {
            if (!person.countsLive(c, today)) {
                if (c.stated()) claims.setStated(c.id(), false, null);
                continue;
            }
            if (latest == null || c.date().isAfter(latest)) latest = c.date();
            boolean halfUp = c.roundsHalfUp(personClaims, policy, settings.rounding(person.sheetId(), c.date()));
            Long live = Rate.forClaim(rates, person.gradeOn(c.date()), c.date(), c.addedMark())
                    .map(r -> Claim.dueCents(c.amountCents(), r.basisPoints(), halfUp)).orElse(null);
            Long figure = c.figure(live);
            if (c.keepsFigure() || person.figuredAtEarlierGrade(c, live, today)) kept = true;
            Long due = c.dueWithCharge(figure, today, d -> settings.latePct(person.sheetId(), d), settings.floor(person.sheetId(), c.date()), halfUp,
                    person.graceOn(settings, c.date()));
            total += due == null ? 0 : due;
            counted++;
            claims.setStated(c.id(), true, due);
        }
        Long dueTotal = net.officefloor.hq.app.setting.Cap.capped(
                !kept && Rate.inForce(rates, person.gradeOn(today), today).isEmpty() ? null : total,
                settings.cap(person.sheetId(), latest == null ? today : latest));
        people.recordStatement(person.id(), dueTotal, today);
        return new Statement(people.find(person.sheetId(), person.id()), dueTotal, counted, null);
    }

    /** The statement as of a date, worked out from the sheet as it stood at the end of that date. */
    private static Statement asOf(Person person, LocalDate date, LocalDate today, PersonRepository people,
            ClaimRepository claims, SheetHistory history) throws StatementRefusedException {
        if (date.isAfter(today)) {
            throw new StatementRefusedException("A statement cannot be taken as of a date after the sheet's today ("
                    + today + ").");
        }
        SheetSnapshot then = history.asOf(person.sheetId(), date);
        Person was = then == null ? null : then.person(person.id());
        if (was == null) {
            throw new StatementRefusedException(person.name() + " was not on the sheet on " + date + ".");
        }
        List<Rate> rates = then.rates();
        LocalDate policy = then.policyDate(date);
        List<Claim> theirs = then.claimsOf(was.id());
        long total = 0;
        boolean kept = false;
        Map<Long, Long> bound = new HashMap<>();
        LocalDate latest = null;
        for (Claim c : theirs) {
            if (!was.countsLive(c, date)) continue;
            if (latest == null || c.date().isAfter(latest)) latest = c.date();
            boolean halfUp = c.roundsHalfUp(theirs, policy, then.rounding(c.date()));
            Long live = Rate.forClaim(rates, was.gradeOn(c.date()), c.date(), c.addedMark())
                    .map(r -> Claim.dueCents(c.amountCents(), r.basisPoints(), halfUp)).orElse(null);
            Long figure = c.figure(live);
            if (c.keepsFigure() || was.figuredAtEarlierGrade(c, live, date)) kept = true;
            Long due = c.dueWithCharge(figure, date, then::latePct, then.floor(c.date()), halfUp,
                    then.graceOn(was, c.date()));
            total += due == null ? 0 : due;
            bound.put(c.id(), due);
        }
        for (Claim c : claims.listForPerson(person.sheetId(), person.id())) {
            if (bound.containsKey(c.id())) {
                claims.setStated(c.id(), true, bound.get(c.id()));
            } else if (c.stated()) {
                claims.setStated(c.id(), false, null);
            }
        }
        Long dueTotal = net.officefloor.hq.app.setting.Cap.capped(
                !kept && Rate.inForce(rates, was.gradeOn(date), date).isEmpty() ? null : total, then.cap(latest == null ? date : latest));
        people.recordStatement(person.id(), dueTotal, date, today);
        return new Statement(people.find(person.sheetId(), person.id()), dueTotal, bound.size(), date);
    }
}
