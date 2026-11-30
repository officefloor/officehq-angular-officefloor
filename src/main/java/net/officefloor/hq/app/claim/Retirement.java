package net.officefloor.hq.app.claim;

import java.time.LocalDate;
import net.officefloor.hq.app.person.PersonRepository;

/** No claim of a retired person dated after their retirement date can be added or edited. */
public final class Retirement {

    private Retirement() {
    }

    public static void refuse(PersonRepository people, String sheetId, long personId, LocalDate date)
            throws InvalidClaimException {
        LocalDate from = people.retiredFrom(sheetId, personId).orElse(null);
        if (from != null && date.isAfter(from)) {
            throw new InvalidClaimException("The person is retired from " + from
                    + ": a claim cannot be dated after that.");
        }
    }
}
