package net.officefloor.hq.app.plan;

import java.util.List;
import net.officefloor.hq.app.claim.ClaimResponse;

/** How many claims a generate made, the claims in the order made, and the sheet's plans as they stand now. */
public record PlansGenerated(int made, List<ClaimResponse> claims, List<PlanResponse> plans) {
}
