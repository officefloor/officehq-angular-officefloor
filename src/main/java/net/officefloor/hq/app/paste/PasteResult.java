package net.officefloor.hq.app.paste;

import java.util.List;
import net.officefloor.hq.app.claim.Claim;

/** A paste done: how many lines went through (each added or updated, then opened), and the claims, in line order. */
public record PasteResult(int added, List<Claim> claims) {
}
