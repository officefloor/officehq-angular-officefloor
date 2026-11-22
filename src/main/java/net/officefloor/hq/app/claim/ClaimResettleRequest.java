package net.officefloor.hq.app.claim;

/** Request body to re-settle a claim: who is acting. */
public record ClaimResettleRequest(String user) {
}
