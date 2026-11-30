package net.officefloor.hq.app.claim;

import java.util.List;

/** A bulk settle that went through: the batch number, how many claims it settled (or sent to PENDING), and those claims. */
public record BulkSettleResponse(Integer batch, int settled, List<ClaimResponse> claims) {
}
