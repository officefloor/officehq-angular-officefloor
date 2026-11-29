package net.officefloor.hq.app.claim;

import java.util.List;

/** A paste as the screen sees it: how many claims were added and the claims, in the order pasted. */
public record PasteResponse(int added, List<ClaimResponse> claims) {
}
