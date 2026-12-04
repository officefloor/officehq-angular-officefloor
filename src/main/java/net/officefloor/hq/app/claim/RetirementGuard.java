package net.officefloor.hq.app.claim;

import java.time.LocalDate;
import net.officefloor.hq.app.person.Person;

/** Refuses a claim date after the person's retirement date. */
final class RetirementGuard {
    private RetirementGuard() {
    }

    static void check(Person person, LocalDate date) throws ClaimAfterRetirementException {
        if (person != null && person.retiredBefore(date)) {
            throw new ClaimAfterRetirementException("The claim's date " + date + " is after " + person.name()
                    + " retired on " + person.retiredFrom() + ".");
        }
    }
}
