package net.officefloor.hq.app.claim;

/** Who adds a proof to a claim, and its kind (receipt or photo; blank: a receipt, chosen by no one). */
public record ClaimProofRequest(String by, String kind) {
}
