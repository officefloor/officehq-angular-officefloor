package net.officefloor.hq.app.claim;

import java.util.List;

/** The result of a bulk open: how many were opened and refused, and the claims as they now stand. */
public record BulkOpened(int opened, int refused, List<Claim> claims) {
}
