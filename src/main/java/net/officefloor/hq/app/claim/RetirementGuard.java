package net.officefloor.hq.app.claim;

import java.time.LocalDate;
import net.officefloor.hq.app.person.Person;

/** Refuses a claim date after the person's retirement date, or within (after the from, before the to of) a past one. */
final class RetirementGuard {
    private RetirementGuard() {
    }

    static void check(Person person, LocalDate date) throws ClaimAfterRetirementException {
        if (person != null && person.retiredBefore(date)) {
            throw new ClaimAfterRetirementException("The claim's date " + date + " is after " + person.name()
                    + " retired on " + person.retiredFrom() + ".");
        }
        net.officefloor.hq.app.person.Hold past = person == null ? null : person.pastRetirementOver(date);
        if (past != null) {
            throw new ClaimAfterRetirementException("The claim's date " + date + " is within " + person.name()
                    + "'s retirement from " + past.from() + " to " + past.to() + ".");
        }
    }
}
