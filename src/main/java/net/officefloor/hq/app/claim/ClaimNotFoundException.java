package net.officefloor.hq.app.claim;

/** No such claim on the sheet. */
public class ClaimNotFoundException extends Exception {
    public ClaimNotFoundException(String sheetId, String claimId) {
        super("No claim " + claimId + " on sheet " + sheetId + ".");
    }
}
