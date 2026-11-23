package net.officefloor.hq.app.claim;

/** The number to audit for a claim's status change: the number it has, or for a void the number it
 *  had; {@code value} is null when the claim has none. */
public record ClaimNumber(Long value) {
}
