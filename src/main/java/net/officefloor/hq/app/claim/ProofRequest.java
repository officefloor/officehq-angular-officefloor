package net.officefloor.hq.app.claim;

/** Body of adding a proof to a claim: the signed-in user and the proof's kind (blank when none is chosen: a receipt). */
public record ProofRequest(String user, String kind) {
}
