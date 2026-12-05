package net.officefloor.hq.app.statement;

import java.time.LocalDate;
import java.util.List;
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
 * counting claim to the rate figure it has now (not the floored one; its late charge and the floor are never bound: they follow the sheet's today, though
 * they count in the due-total) and unbinds the rest (a claim deferred past today among them), and records the statement on the person.
 */
public class TakeStatement {
    public Statement apply(@Val Person loaded, PersonRepository people, ClaimRepository claims,
            RateRepository rateStore, SheetRepository sheets, SettingsRepository settings) {
        people.lock(loaded.id());
        Person person = people.find(loaded.sheetId(), loaded.id());
        LocalDate today = sheets.today(person.sheetId());
        List<Rate> rates = rateStore.list(person.sheetId());
        LocalDate policy = settings.policyDate(person.sheetId(), today);
        long total = 0;
        boolean kept = false;
        int counted = 0;
        List<Claim> personClaims = claims.listForPerson(person.sheetId(), person.id());
        for (Claim c : personClaims) {
            if (!person.countsLive(c, today)) {
                if (c.stated()) claims.setStated(c.id(), false, null);
                continue;
            }
            boolean halfUp = c.roundsHalfUp(personClaims, policy);
            Long live = Rate.inForce(rates, person.gradeOn(c.date()), c.date())
                    .map(r -> Claim.dueCents(c.amountCents(), r.basisPoints(), halfUp)).orElse(null);
            Long figure = c.figure(live);
            if (c.keepsFigure() || person.figuredAtEarlierGrade(c, live, today)) kept = true;
            Long due = c.dueWithCharge(figure, today, d -> settings.latePct(person.sheetId(), d), settings.floor(person.sheetId(), c.date()), halfUp);
            total += due == null ? 0 : due;
            counted++;
            claims.setStated(c.id(), true, figure);
        }
        Long dueTotal = net.officefloor.hq.app.setting.Cap.capped(
                !kept && Rate.inForce(rates, person.gradeOn(today), today).isEmpty() ? null : total,
                settings.cap(person.sheetId()));
        people.recordStatement(person.id(), dueTotal, today);
        return new Statement(people.find(person.sheetId(), person.id()), dueTotal, counted);
    }
}
