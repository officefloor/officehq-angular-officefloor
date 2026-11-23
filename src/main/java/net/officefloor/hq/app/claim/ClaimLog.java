package net.officefloor.hq.app.claim;

import java.math.BigDecimal;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.rate.Rate;
import net.officefloor.hq.app.rate.RateRepository;
import net.officefloor.hq.app.sheet.Sheet;

/** Writes a line to a claim's status log for the status it now has: who made the change, the sheet's
 *  today and the due the claim shows at that moment ("n/a" when none). */
public final class ClaimLog {

    private ClaimLog() {
    }

    /** Log the claim's current status, its person looked up on the sheet. */
    public static void record(Claim claim, Sheet sheet, PersonRepository people, RateRepository rates, String user) {
        Person person = people.findByIdAndSheetId(claim.getPersonId(), sheet.getId()).orElse(null);
        record(claim, sheet, person, rates, user);
    }

    /** Log the claim's current status for its {@code person} (null: no rate applies). */
    public static void record(Claim claim, Sheet sheet, Person person, RateRepository rates, String user) {
        BigDecimal pct = null;
        if (person != null) {
            String grade = person.gradeOn(claim.getDate());
            pct = Rate.pctOn(rates.findBySheetIdAndGrade(sheet.getId(), grade), grade, claim.getDate());
        }
        BigDecimal due = ClaimResponse.shownDue(claim, pct, sheet.getFloor(), sheet.getTerms(), sheet.getToday(),
                sheet.getLatePct(), sheet.policyDateInForce());
        claim.appendStatusLog(claim.getStatus().name() + " by " + user + " on " + sheet.getToday() + " due="
                + (due == null ? "n/a" : due.toPlainString()));
    }
}
