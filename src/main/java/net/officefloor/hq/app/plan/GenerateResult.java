package net.officefloor.hq.app.plan;

import java.util.List;
import net.officefloor.hq.app.claim.Claim;

/** A generate done: how many claims were made (on this sheet and on the descendant sheets plans name), those made on this
 * sheet in the order made, and every plan as it is now. */
public record GenerateResult(int made, List<Claim> claims, List<Plan> plans) {
}
