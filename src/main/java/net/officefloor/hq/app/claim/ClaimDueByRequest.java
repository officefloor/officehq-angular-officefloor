package net.officefloor.hq.app.claim;

/** Request body to set a claim's due-by: who is acting and the new due-by (yyyy-mm-dd). */
public record ClaimDueByRequest(String user, String dueBy) {
}
