package net.officefloor.hq.app.claim;

/** Request body to hold or release a claim: who is acting. */
public record ClaimHoldRequest(String user) {
}
