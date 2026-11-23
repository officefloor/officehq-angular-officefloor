package net.officefloor.hq.app.claim;

import java.time.LocalDate;
import net.officefloor.hq.app.person.Person;

/** The rule of a retired person's claims: none may be dated after their retirement date,
 *  nor after the from and before the to of a past retirement. */
final class RetiredPeople {

    private RetiredPeople() {
    }

    static void refuseIfAfterRetirement(Person person, LocalDate date) throws InvalidClaimException {
        if (person.retiredBefore(date)) {
            throw new InvalidClaimException(person.getName() + " was retired " + person.retirementCovering(date)
                    + ": a claim cannot be dated within that.");
        }
    }
}
