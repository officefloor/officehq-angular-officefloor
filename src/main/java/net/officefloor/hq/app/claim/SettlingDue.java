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
 * its person's last statement; else its live due at its person's grade's rate in force on
 * its date (no floor) — raised to at least the floor in force on its date, then with its late charge on that floored figure on the sheet's today
 * (a correction takes neither), frozen in.
 */
final class SettlingDue {
    private SettlingDue() {
    }

    static Long of(Claim claim, ClaimRepository repository, PersonRepository people, RateRepository rates,
            SettingsRepository settings, SheetRepository sheets) {
        Person person = people.find(claim.sheetId(), claim.personId());
        LocalDate today = sheets.today(claim.sheetId());
        boolean halfUp = claim.roundsHalfUp(repository.list(claim.sheetId()), settings.policyDate(claim.sheetId(), today),
                settings.rounding(claim.sheetId(), claim.date()));
        Long live = person == null ? null : Rate.forClaim(rates.effective(claim.sheetId()), person.gradeOn(claim.date()), claim.date(), claim.addedMark())
                .map(r -> Claim.dueCents(claim.amountCents(), r.basisPoints(), halfUp))
                .orElse(null);
        return claim.dueWithCharge(claim.figure(live), today,
                d -> settings.latePct(claim.sheetId(), d), settings.floor(claim.sheetId(), claim.date()), halfUp,
                person == null ? 0 : person.graceOn(settings, claim.date()));
    }
}
