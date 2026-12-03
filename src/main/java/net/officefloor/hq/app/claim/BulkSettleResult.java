package net.officefloor.hq.app.claim;

import java.util.List;

/** The answer to a bulk settle: how many were settled (or went to PENDING) and refused, and those claims. */
public record BulkSettleResult(int settled, int refused, List<Claim> claims) {
}
