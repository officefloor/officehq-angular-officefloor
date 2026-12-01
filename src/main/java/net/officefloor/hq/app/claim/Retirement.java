package net.officefloor.hq.app.claim;

import java.time.LocalDate;
import net.officefloor.hq.app.person.PersonRepository;

/**
 * No claim of a retired person dated after their retirement date can be added or edited, nor one dated after the
 * from-date and before the to-date of one of their past retirements.
 */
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
        String day = date.toString();
        for (net.officefloor.hq.app.person.PastRetirement past : people.pastRetirements(sheetId, personId)) {
            if (past.excludes(day)) {
                throw new InvalidClaimException("The person was retired from " + past.from() + " to " + past.to()
                        + ": a claim cannot be dated between those.");
            }
        }
    }
}
