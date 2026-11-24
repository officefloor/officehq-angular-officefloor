package net.officefloor.hq.app.claim;

import java.util.List;

/** The result of a bulk settle: how many were settled (SETTLED or PENDING) and refused, and the claims as they now stand. */
public record BulkSettled(int settled, int refused, List<Claim> claims) {
}
