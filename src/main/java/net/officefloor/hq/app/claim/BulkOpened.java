package net.officefloor.hq.app.claim;

import java.util.List;

/** The result of a bulk open: how many were opened and refused, and the opened claims as stored now. */
public record BulkOpened(int opened, int refused, List<ClaimResponse> claims) {
}
