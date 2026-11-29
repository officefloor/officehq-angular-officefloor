package net.officefloor.hq.app.claim;

import java.util.List;

/**
 * A paste as the screen sees it: how many lines went through (each added or updated a claim and opened
 * it) and those claims as they stand now, in the order pasted.
 */
public record PasteResponse(int added, List<ClaimResponse> claims) {
}
