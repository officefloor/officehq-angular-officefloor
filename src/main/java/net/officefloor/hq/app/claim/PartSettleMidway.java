package net.officefloor.hq.app.claim;

import net.officefloor.hq.app.rollup.RollupSnapshot;

/** A part-settle's new claim and the sheet's figures once it was split off, before it was settled. */
public record PartSettleMidway(Claim claim, ClaimNumber number, RollupSnapshot afterSplit) {
}
