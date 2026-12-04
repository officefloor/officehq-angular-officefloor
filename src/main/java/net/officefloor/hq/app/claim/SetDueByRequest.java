package net.officefloor.hq.app.claim;

/** The body of setting a claim's due-by directly: the new due-by (yyyy-mm-dd). */
public record SetDueByRequest(String dueBy) {
}
