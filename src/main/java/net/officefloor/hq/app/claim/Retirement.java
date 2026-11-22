package net.officefloor.hq.app.claim;

import java.time.LocalDate;
import net.officefloor.hq.app.person.Person;

/** A retired person takes no claim dated after their retirement date; on or before it is allowed. */
public final class Retirement {
    private Retirement() {
    }

    public static void refuse(Person person, LocalDate date) throws InvalidClaimException {
        if (person.retired() && date.isAfter(person.retiredFrom())) {
            throw new InvalidClaimException(person.name() + " is retired from " + person.retiredFrom()
                    + "; a claim dated after that cannot be added");
        }
    }
}
