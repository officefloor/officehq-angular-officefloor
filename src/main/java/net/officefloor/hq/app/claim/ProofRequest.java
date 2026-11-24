package net.officefloor.hq.app.claim;

/** Body of adding a proof: kind is receipt or photo, blank or left out for none chosen (a receipt). */
public record ProofRequest(String kind) {
}
