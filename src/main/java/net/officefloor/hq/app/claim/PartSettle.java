package net.officefloor.hq.app.claim;

import net.officefloor.hq.app.rollup.Figures;

/** A part-settle just made: the split, the sheet's figures right after it, and the new claim as settled (or PENDING). */
public record PartSettle(ClaimSplit split, Figures afterSplit, Claim settled) {
}
