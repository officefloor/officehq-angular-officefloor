package net.officefloor.hq.app.claim;

import java.util.List;

/** The pasted lines, in order, each checked by the claim form's rules. */
public record PastedClaims(List<PastedClaim> lines) {
}
