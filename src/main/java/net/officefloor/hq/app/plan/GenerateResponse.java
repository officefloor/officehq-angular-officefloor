package net.officefloor.hq.app.plan;

import java.util.List;
import net.officefloor.hq.app.claim.ClaimResponse;

/** The result of a generate as the screen sees it: how many claims were made, those claims, and the plans as they stand now. */
public record GenerateResponse(int made, List<ClaimResponse> claims, List<PlanResponse> plans) {
}
