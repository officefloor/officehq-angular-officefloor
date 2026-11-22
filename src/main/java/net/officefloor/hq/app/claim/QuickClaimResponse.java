package net.officefloor.hq.app.claim;

import net.officefloor.hq.app.person.PersonResponse;

/** A quick-added claim as the screen receives it, with its person and whether the person is new. */
public record QuickClaimResponse(PersonResponse person, boolean personAdded, ClaimResponse claim) {
    public static QuickClaimResponse from(QuickClaim q, net.officefloor.hq.app.person.NameTree tree) {
        return new QuickClaimResponse(PersonResponse.from(q.person(), tree), q.personAdded(), ClaimResponse.from(q.claim()));
    }
}
