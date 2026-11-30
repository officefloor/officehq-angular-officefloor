package net.officefloor.hq.app.claim;

/** Body of a status change of a claim: the signed-in user and the action (open, settle, void, approve or reject),
 * and the reason given for a rejection, and the date (yyyy-mm-dd) a settle is as of (blank for none). */
public record StatusChangeRequest(String user, String action, String reason, String on) {
    /** A change with no settle-as-of date. */
    public StatusChangeRequest(String user, String action, String reason) {
        this(user, action, reason, null);
    }
}
