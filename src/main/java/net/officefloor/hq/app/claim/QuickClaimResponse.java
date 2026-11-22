package net.officefloor.hq.app.claim;

import net.officefloor.hq.app.person.PersonResponse;

/** A quick-added claim as the screen receives it, with its person and whether the person is new. */
public record QuickClaimResponse(PersonResponse person, boolean personAdded, ClaimResponse claim) {
    public static QuickClaimResponse from(QuickClaim q) {
        return new QuickClaimResponse(PersonResponse.from(q.person()), q.personAdded(), ClaimResponse.from(q.claim()));
    }
}
