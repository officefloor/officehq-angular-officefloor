package net.officefloor.hq.app.claim;

/** Request body to re-date a claim: who is acting and the claim's new date (yyyy-mm-dd). */
public record ClaimRedateRequest(String user, String date) {
}
