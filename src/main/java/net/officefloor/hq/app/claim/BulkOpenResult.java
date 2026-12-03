package net.officefloor.hq.app.claim;

import java.util.List;

/** The answer to a bulk open: how many were opened and refused, and the claims opened. */
public record BulkOpenResult(int opened, int refused, List<Claim> claims) {
}
