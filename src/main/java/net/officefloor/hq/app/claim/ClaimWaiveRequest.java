package net.officefloor.hq.app.claim;

/** Request body to waive a claim's late charge: who is acting. */
public record ClaimWaiveRequest(String user) {
}
