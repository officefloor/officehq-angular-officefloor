package net.officefloor.hq.app.claim;

import java.time.LocalDate;
import net.officefloor.hq.app.person.Person;

/** A retired person takes no claim dated after their retirement date; on or before it is allowed.
 * Nor one dated after the from-date and before the to-date of a past retirement. */
public final class Retirement {
    private Retirement() {
    }

    public static void refuse(Person person, LocalDate date) throws InvalidClaimException {
        if (person.retired() && date.isAfter(person.retiredFrom())) {
            throw new InvalidClaimException(person.name() + " is retired from " + person.retiredFrom()
                    + "; a claim dated after that cannot be added");
        }
        for (var past : person.pastRetirements()) {
            if (past.within(date)) {
                throw new InvalidClaimException(person.name() + " was retired from " + past.from() + " to " + past.to()
                        + "; a claim dated within that cannot be added");
            }
        }
    }
}
