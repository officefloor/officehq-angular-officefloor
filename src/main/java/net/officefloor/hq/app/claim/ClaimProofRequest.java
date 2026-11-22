package net.officefloor.hq.app.claim;

/** Request body to add a proof to a claim: who is acting, and the proof's kind (receipt or photo; blank or left out: receipt). */
public record ClaimProofRequest(String user, String kind) {
}
