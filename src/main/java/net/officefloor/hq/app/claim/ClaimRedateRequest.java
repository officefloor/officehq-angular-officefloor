package net.officefloor.hq.app.claim;

/** Who re-dates a claim, and its new date (yyyy-mm-dd). */
public record ClaimRedateRequest(String by, String date) {
}
