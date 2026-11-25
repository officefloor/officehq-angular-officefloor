package net.officefloor.hq.app.claim;

/** The body of setting a claim's due-by directly: the new due-by (yyyy-mm-dd), and the user. */
public record ClaimDueByRequest(String dueBy, String user) {
}
