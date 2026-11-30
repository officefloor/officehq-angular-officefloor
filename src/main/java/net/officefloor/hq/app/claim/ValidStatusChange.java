package net.officefloor.hq.app.claim;

/** A checked status change of a claim; the reason is the rejection's, or the void reason chosen
 * from the sheet's list (null for any other action, or a void while the list is empty); and the date a settle is
 * as of, on or before the sheet's today (null for none: settled as it stands now). */
public record ValidStatusChange(String sheetId, String user, ClaimStatus.Action action, String reason,
        java.time.LocalDate on) {
    /** A change with no settle-as-of date. */
    public ValidStatusChange(String sheetId, String user, ClaimStatus.Action action, String reason) {
        this(sheetId, user, action, reason, null);
    }
}
