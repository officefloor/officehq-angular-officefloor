package net.officefloor.hq.app.paste;

import java.util.List;
import net.officefloor.hq.app.claim.ClaimResponse;

/** How many claims a paste added, and the claims added in the order pasted. */
public record PastedClaims(int added, List<ClaimResponse> claims) {
}
