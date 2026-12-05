package net.officefloor.hq.app.claim;

/** The body of adding a proof: its kind, receipt or photo (blank: none chosen, so a receipt). */
public record ProofRequest(String kind) {
}
