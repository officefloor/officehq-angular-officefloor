package net.officefloor.hq.app.claim;

/** Body of adding a proof to a claim: the signed-in user. */
public record ProofRequest(String user) {
}
