package net.officefloor.hq.app.claim;

/** The body of adding a proof to a claim: the user, and the proof's kind (receipt or photo; blank: receipt, not recorded as chosen). */
public record ClaimProofRequest(String user, String kind) {
}
