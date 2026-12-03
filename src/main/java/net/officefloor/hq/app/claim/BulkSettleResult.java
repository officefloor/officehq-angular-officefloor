package net.officefloor.hq.app.claim;

import java.util.List;

/**
 * The answer to a bulk settle: how many were settled (or went to PENDING) and refused, those claims, and the
 * number of the batch it made (null when it settled none).
 */
public record BulkSettleResult(int settled, int refused, List<Claim> claims, Integer batch) {
}
