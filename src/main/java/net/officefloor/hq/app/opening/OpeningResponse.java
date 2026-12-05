package net.officefloor.hq.app.opening;

import net.officefloor.hq.app.claim.Claim;

/** A person's opening for a period as the screen reads it: ids and the amount with two decimals. */
public record OpeningResponse(String personId, String periodId, String amount) {
    public static OpeningResponse from(OpeningRepository.Opening o) {
        return new OpeningResponse(String.valueOf(o.personId()), String.valueOf(o.periodId()), Claim.money(o.cents()));
    }
}
