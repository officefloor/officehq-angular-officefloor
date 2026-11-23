package net.officefloor.hq.app.claim;

import java.time.LocalDate;
import net.officefloor.hq.app.person.Person;

/** The rule of a retired person's claims: none may be dated after their retirement date. */
final class RetiredPeople {

    private RetiredPeople() {
    }

    static void refuseIfAfterRetirement(Person person, LocalDate date) throws InvalidClaimException {
        if (person.retiredBefore(date)) {
            throw new InvalidClaimException(person.getName() + " is retired from " + person.getRetiredFrom()
                    + ": a claim cannot be dated after that.");
        }
    }
}
