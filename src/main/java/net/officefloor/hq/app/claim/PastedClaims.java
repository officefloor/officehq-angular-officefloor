package net.officefloor.hq.app.claim;

import java.util.List;

/** The claims a paste added or updated and opened, in the order pasted. */
public record PastedClaims(List<Claim> claims) {
}
