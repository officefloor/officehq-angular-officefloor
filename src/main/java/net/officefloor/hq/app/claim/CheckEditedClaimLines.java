package net.officefloor.hq.app.claim;

import net.officefloor.plugin.variable.Val;

/** Refuses an edit that types another amount for a claim with lines: its amount is its lines added up. */
public class CheckEditedClaimLines {
    public void check(@Val ValidClaim request, @Val Claim claim, ClaimLines lines) throws InvalidClaimException {
        if (request.amountCents() != claim.amountCents() && lines.has(claim.id())) {
            throw new InvalidClaimException("The claim's amount is the sum of its lines; it cannot be typed.");
        }
    }
}
