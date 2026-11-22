package net.officefloor.hq.app.claim;

import java.util.List;

/** The claims a generate of the plans made, in the order made. */
public record PlanClaims(List<Claim> claims) {
}
