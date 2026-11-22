package net.officefloor.hq.app.claim;

/** Request body to add a proof to a claim: who is acting. */
public record ClaimProofRequest(String user) {
}
