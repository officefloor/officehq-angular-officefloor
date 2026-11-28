package net.officefloor.hq.app.claim;

/** Who sets a claim's due-by, and its new due-by (yyyy-mm-dd). */
public record ClaimDueByRequest(String by, String dueBy) {
}
