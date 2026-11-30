package net.officefloor.hq.app.claim;

/** Body of setting a claim's due-by directly: the signed-in user and the new due-by (yyyy-mm-dd). */
public record DueBySetRequest(String user, String dueBy) {
}
