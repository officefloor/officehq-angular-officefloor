package net.officefloor.hq.app.plan;

import java.util.List;
import net.officefloor.hq.app.claim.ClaimResponse;

/** A generate as the screen receives it: how many claims were made, the claims in the order made, and the plans now. */
public record PlansGeneratedResponse(int made, List<ClaimResponse> claims, List<PlanResponse> plans) {
}
