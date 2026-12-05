package net.officefloor.hq.app.claim;

import java.util.List;

/** Every line of a paste, checked, in the order pasted. */
public record PastedClaims(List<PastedClaim> lines) {
}
