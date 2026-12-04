package net.officefloor.hq.app.plan;

import java.util.List;
import net.officefloor.hq.app.claim.Claim;

/** A plan after its amount changed, and the DRAFT claims of this sheet it edited to the new amount. */
public record PlanAmountResult(Plan plan, List<Claim> claims) {
}
