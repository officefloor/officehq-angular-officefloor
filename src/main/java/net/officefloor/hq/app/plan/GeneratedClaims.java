package net.officefloor.hq.app.plan;

import java.util.List;
import net.officefloor.hq.app.claim.Claim;
import net.officefloor.hq.app.claim.ValidClaim;

/** The claims a generate made, in the order made, each with the checked values it was made from. */
public record GeneratedClaims(List<Made> claims) {
    public record Made(ValidClaim request, Claim claim) {
    }
}
