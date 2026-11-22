package net.officefloor.hq.app.claim;

/** A validated change of a claim's status. */
public record ClaimStatusChange(String sheetId, String user, ClaimStatus.Action action, String reason) {
    public ClaimStatusChange(String sheetId, String user, ClaimStatus.Action action) {
        this(sheetId, user, action, null);
    }
}
