package net.officefloor.hq.app.paste;

import java.util.List;
import net.officefloor.hq.app.claim.Claim;

/** A paste done: how many claims were added, and the claims, in the order of their lines. */
public record PasteResult(int added, List<Claim> claims) {
}
