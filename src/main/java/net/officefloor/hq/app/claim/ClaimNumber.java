package net.officefloor.hq.app.claim;

/** The number to audit for a claim's status change: the number it has (a voided claim keeps it); {@code value} is null when the claim has none. */
public record ClaimNumber(String value) {
}
