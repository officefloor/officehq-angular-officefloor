package net.officefloor.hq.app.plan;

import java.util.List;
import net.officefloor.hq.app.claim.Claim;

/** What a generate made: how many claims, the claims (in the order made) and the sheet's plans. */
public record PlansGenerated(int made, List<Claim> claims, List<Plan> plans) {
}
