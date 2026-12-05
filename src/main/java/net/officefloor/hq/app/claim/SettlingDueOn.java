package net.officefloor.hq.app.claim;

import java.time.LocalDate;
import net.officefloor.hq.app.history.SheetHistory;
import net.officefloor.hq.app.history.SheetSnapshot;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.rate.Rate;
import net.officefloor.hq.app.sheet.SheetRepository;

/**
 * The due a claim is fixed at when settled as of a date: its due as it stood at the end of that date, worked out
 * from the sheet as it stood then (every change made while the sheet's today was on or before it), with that date
 * standing in for the sheet's today, as the as-of view shows it. Refused when the date is after the sheet's today
 * or the claim was not on the sheet then.
 */
final class SettlingDueOn {
    private SettlingDueOn() {
    }

    static Long of(Claim claim, LocalDate date, SheetRepository sheets, SheetHistory history)
            throws InvalidClaimStatusException {
        LocalDate today = sheets.today(claim.sheetId());
        if (today != null && date.isAfter(today)) {
            throw new InvalidClaimStatusException(
                    "A claim cannot be settled as of a date after the sheet's today (" + today + ").");
        }
        SheetSnapshot then = history.asOf(claim.sheetId(), date);
        Claim was = then == null ? null
                : then.claims().stream().filter(c -> c.id() == claim.id()).findFirst().orElse(null);
        if (was == null) {
            throw new InvalidClaimStatusException("The claim was not on the sheet on " + date + ".");
        }
        if (was.status() == ClaimStatus.SETTLED && was.settledDueCents() != null) {
            return was.settledDueCents();
        }
        Person person = then.person(was.personId());
        boolean halfUp = was.roundsHalfUp(then.claims(), then.policyDate(date),
                then.rounding(was.date()));
        Long live = person == null ? null
                : Rate.forClaim(then.rates(), person.gradeOn(was.date()), was.date(), was.addedMark())
                        .map(r -> Claim.dueCents(was.amountCents(), r.basisPoints(), halfUp)).orElse(null);
        return was.dueWithCharge(was.figure(live), date, then::latePct, then.floor(was.date()), halfUp,
                person == null ? 0 : then.graceOn(person, was.date()));
    }
}
