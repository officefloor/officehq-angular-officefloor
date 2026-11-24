package net.officefloor.hq.app.claim;

import java.util.List;

/** The result of a bulk settle: how many were settled (SETTLED or PENDING) and refused, the claims as they now stand, and the number of the settle batch it made (null when it settled none). */
public record BulkSettled(int settled, int refused, List<Claim> claims, Integer batch) {
}
