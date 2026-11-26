package net.officefloor.hq.app.sheet;

/** Body of adding a proof to a claim: its kind (receipt or photo; blank or null: receipt, not audited). */
public record ProofRequest(String kind) {
}
