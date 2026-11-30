package net.officefloor.hq.app.claim;

/** A part-settle that went through: the split it made (the new claim as opened) and the new claim settled (or pending). */
public record PartSettled(SplitResponse split, ClaimResponse settled) {
}
