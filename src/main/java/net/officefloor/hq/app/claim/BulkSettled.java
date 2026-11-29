package net.officefloor.hq.app.claim;

import java.util.List;

/**
 * The result of a bulk settle: how many were settled (or left pending) and refused, those claims as stored now,
 * and the number of the sheet's last batch (0 for none).
 */
public record BulkSettled(int settled, int refused, List<ClaimResponse> claims, int lastBatch) {
}
