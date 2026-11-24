package net.officefloor.hq.app.claim;

/** The body of a claim's re-dating: the new date (yyyy-mm-dd), and the user. */
public record ClaimRedateRequest(String date, String user) {
}
