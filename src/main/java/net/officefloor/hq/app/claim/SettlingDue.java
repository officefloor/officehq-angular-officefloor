package net.officefloor.hq.app.claim;

import java.time.LocalDate;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.rate.Rate;
import net.officefloor.hq.app.rate.RateRepository;
import net.officefloor.hq.app.setting.SettingsRepository;
import net.officefloor.hq.app.sheet.SheetRepository;

/**
 * The due a claim would be fixed at if settled now, in cents (null when none): its figure — the one bound at
 * its person's last statement, except while PENDING; else its live due at its person's grade's rate in force on
 * its date, at least the sheet's floor — with its late charge on the sheet's today frozen in.
 */
final class SettlingDue {
    private SettlingDue() {
    }

    static Long of(Claim claim, ClaimRepository repository, PersonRepository people, RateRepository rates,
            SettingsRepository settings, SheetRepository sheets) {
        Person person = people.find(claim.sheetId(), claim.personId());
        LocalDate today = sheets.today(claim.sheetId());
        boolean halfUp = claim.roundsHalfUp(repository.list(claim.sheetId()), settings.policyDate(claim.sheetId(), today));
        Long live = person == null ? null : Rate.inForce(rates.list(claim.sheetId()), person.gradeOn(claim.date()), claim.date())
                .map(r -> Claim.liveDueCents(claim.amountCents(), r.basisPoints(), settings.floor(claim.sheetId()), halfUp))
                .orElse(null);
        return claim.dueWithCharge(claim.figure(live), settings.terms(claim.sheetId()), today,
                settings.latePct(claim.sheetId()), halfUp);
    }
}
